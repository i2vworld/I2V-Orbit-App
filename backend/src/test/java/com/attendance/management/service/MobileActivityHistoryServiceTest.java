package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileActivityHistoryDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@JdbcTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:mobile-activity-history;DB_CLOSE_DELAY=-1;MODE=MSSQLServer;NON_KEYWORDS=YEAR,MONTH,DATE,ROLE,VALUE,KEY",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:mobile-features-test-schema.sql"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(MobileActivityHistoryService.class)
class MobileActivityHistoryServiceTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MobileActivityHistoryService service;

    @MockitoBean
    private RbacService rbacService;

    @BeforeEach
    void seed() {
        jdbc.update("DELETE FROM dbo.Expense");
        jdbc.update("DELETE FROM dbo.GeneralActivities");
        jdbc.update("DELETE FROM dbo.UserDetails");
        user("testfo", "TE000001");
        user("other", "TE000001");

        // A1: legacy app row - flat farmer/crop/brand/village/count/remarks blank, values in JsonData.
        String legacyJson = """
                {"GeneralActivity":"LKP0527","GeneralActivityValue":"Farmer field visit",
                 "L5Value":"Ieeja","DateOfGeneralActivity":"Jul 31, 2026",
                 "Brand":["BR0014"],"BrandValue":["Confidor Super"],
                 "Crop":["C0026"],"CropValue":["COTTON"],
                 "GeneralActivityFarmerName":"Ravi","GeneralActivityFarmerMobile":"9876543210",
                 "GeneralActivityFarmersCount":"12","GeneralActivityRemarks":"good ",
                 "Activity":"LC0043","ActivityValue":"Farmer Engagement","GeneralLocalId":"loc-1"}
                """;
        jdbc.update("""
                INSERT INTO dbo.GeneralActivities
                (_id, GeneralLocalId, Activity, ActivityValue, GeneralActivity, GeneralActivityValue,
                 GeneralActivityFarmerName, GeneralActivityFarmerMobile, CropValue, BrandValue,
                 GeneralActivityVillage, GeneralActivityFarmersCount, GeneralActivityRemarks,
                 JsonData, DateOfGeneralActivity, Status, CreatedBy, CreatedDate,
                 GeneralActivityPhoto1, L5Value, L5Name, TenantId)
                VALUES ('A1', 'loc-1', 'LC0043', 'Farmer Engagement', 'LKP0527', 'Farmer field visit',
                        NULL, NULL, NULL, NULL, NULL, NULL, NULL,
                        ?, '2026-07-31T06:30:00.000+0000', 'Completed', 'testfo',
                        '2026-07-31T02:52:20.330+0000', 'https://cdn.example/1.jpg', 'Ieeja', 'Ieeja',
                        'TE000001')
                """, legacyJson);

        // A2: mobile-submitted row - flat columns populated.
        String mobileJson = """
                {"Activity":"LC0043","ActivityValue":"Farmer Engagement","GeneralActivity":"LKP0527",
                 "GeneralActivityValue":"Farmer field visit","GeneralActivityFarmerName":"New Farmer",
                 "GeneralActivityFarmerMobile":"1112223334","CropValue":["MAIZE"],
                 "BrandValue":["BrandX"],"GeneralActivityRemarks":"Demo done","GeneralLocalId":"loc-2",
                 "LocalCreatedDate":"2026-12-30T04:00:01.000+0000"}
                """;
        jdbc.update("""
                INSERT INTO dbo.GeneralActivities
                (_id, GeneralActivityId, GeneralLocalId, GeneralActivity, Activity,
                 GeneralActivityValue, ActivityValue, GeneralActivityFarmerName,
                 GeneralActivityFarmerMobile, CropValue, BrandValue, GeneralActivityVillage,
                 GeneralActivityFarmersCount, GeneralActivityRemarks, JsonData,
                 DateOfGeneralActivity, Status, CreatedBy, CreatedDate, TenantId, TenantName)
                VALUES ('A2', 'loc-2', 'loc-2', 'LKP0527', 'LC0043', 'Farmer field visit',
                        'Farmer Engagement', 'New Farmer', '1112223334', 'MAIZE', 'BrandX',
                        'Village Two', '5', 'Demo done', ?, '2026-12-30T04:00:00.000+0000',
                        'Completed', 'testfo', '2026-12-30T04:00:01.000+0000', 'TE000001', 'TENANT ONE')
                """, mobileJson);

        // A0: older own row - flat date blank, legacy "MMM d, yyyy" in JsonData, photo only in slot 5.
        String json0 = """
                {"GeneralActivity":"LKP0552","GeneralActivityValue":"Retailer visit","L5Value":"BOATH",
                 "DateOfGeneralActivity":"Mar 6, 2026","Brand":[],"BrandValue":[],"Crop":[],
                 "CropValue":[],"GeneralActivityFarmerName":"","GeneralActivityFarmerMobile":"",
                 "GeneralActivityRemarks":"Nativo","GeneralActivityFarmersCount":"",
                 "GeneralLocalId":"loc-0"}
                """;
        jdbc.update("""
                INSERT INTO dbo.GeneralActivities
                (_id, GeneralLocalId, Activity, ActivityValue, GeneralActivity, GeneralActivityValue,
                 JsonData, DateOfGeneralActivity, Status, CreatedBy, CreatedDate,
                 GeneralActivityPhoto5, TenantId)
                VALUES ('A0', 'loc-0', 'LC0044', 'Retailer Engagement', 'LKP0552', 'Retailer visit',
                        ?, NULL, 'Completed', 'testfo', '2026-03-06T10:00:00.000+0000',
                        'https://cdn.example/5.jpg', 'TE000001')
                """, json0);

        // Another employee in the same tenant.
        insertSimpleActivity("A3", "loc-3", "other", "TE000001", "2026-12-30T05:00:00.000+0000");
        // Same employee name but another tenant.
        insertSimpleActivity("A4", "loc-4", "testfo", "TE000002", "2026-12-30T06:00:00.000+0000");

        // Expense linked to A1 (same tenant) and one for the other tenant that must not match.
        jdbc.update("INSERT INTO dbo.Expense (_id, ActivityLocalId, TenantId) VALUES ('E1', 'loc-1', 'TE000001')");
        jdbc.update("INSERT INTO dbo.Expense (_id, ActivityLocalId, TenantId) VALUES ('E2', 'loc-0', 'TE000002')");
    }

    @Test
    void listReturnsOwnActivitiesWithJsonFallbackFlagsAndSearch() {
        givenFeature("testfo", false, "FT0028");

        MobileActivityHistoryDto.ActivityHistoryPage page = service.activities("testfo", null, 50);

        assertThat(page.content()).extracting(MobileActivityHistoryDto.ActivityHistoryRow::id)
                .containsExactly("A2", "A1", "A0");

        MobileActivityHistoryDto.ActivityHistoryRow latest = page.content().get(0);
        assertThat(latest.localId()).isEqualTo("loc-2");
        assertThat(latest.categoryName()).isEqualTo("Farmer Engagement");
        assertThat(latest.activityName()).isEqualTo("Farmer field visit");
        assertThat(latest.farmerName()).isEqualTo("New Farmer");
        assertThat(latest.farmerMobile()).isEqualTo("1112223334");
        assertThat(latest.crop()).isEqualTo("MAIZE");
        assertThat(latest.brand()).isEqualTo("BrandX");
        assertThat(latest.village()).isEqualTo("Village Two");
        assertThat(latest.farmersCount()).isEqualTo(5);
        assertThat(latest.remarks()).isEqualTo("Demo done");
        assertThat(latest.status()).isEqualTo("Completed");
        assertThat(latest.activityDate()).isEqualTo("2026-12-30");
        assertThat(latest.createdAt()).isEqualTo("2026-12-30T04:00:01.000+0000");
        assertThat(latest.hasPhotos()).isFalse();
        assertThat(latest.expenseLinked()).isFalse();

        MobileActivityHistoryDto.ActivityHistoryRow legacy = page.content().get(1);
        assertThat(legacy.localId()).isEqualTo("loc-1");
        assertThat(legacy.categoryName()).isEqualTo("Farmer Engagement");
        assertThat(legacy.activityName()).isEqualTo("Farmer field visit");
        assertThat(legacy.farmerName()).isEqualTo("Ravi");
        assertThat(legacy.farmerMobile()).isEqualTo("9876543210");
        assertThat(legacy.crop()).isEqualTo("COTTON");
        assertThat(legacy.brand()).isEqualTo("Confidor Super");
        assertThat(legacy.village()).isEqualTo("Ieeja");
        assertThat(legacy.farmersCount()).isEqualTo(12);
        assertThat(legacy.remarks()).isEqualTo("good");
        assertThat(legacy.status()).isEqualTo("Completed");
        assertThat(legacy.activityDate()).isEqualTo("2026-07-31");
        assertThat(legacy.createdAt()).isEqualTo("2026-07-31T02:52:20.330+0000");
        assertThat(legacy.hasPhotos()).isTrue();
        assertThat(legacy.expenseLinked()).isTrue();

        MobileActivityHistoryDto.ActivityHistoryRow retailer = page.content().get(2);
        assertThat(retailer.categoryName()).isEqualTo("Retailer Engagement");
        assertThat(retailer.activityName()).isEqualTo("Retailer visit");
        assertThat(retailer.farmerName()).isNull();
        assertThat(retailer.farmerMobile()).isNull();
        assertThat(retailer.crop()).isNull();
        assertThat(retailer.brand()).isNull();
        assertThat(retailer.village()).isEqualTo("BOATH");
        assertThat(retailer.farmersCount()).isNull();
        assertThat(retailer.remarks()).isEqualTo("Nativo");
        assertThat(retailer.activityDate()).isEqualTo("2026-03-06");
        assertThat(retailer.hasPhotos()).isTrue();
        assertThat(retailer.expenseLinked()).isFalse();

        assertThat(ids(service.activities("testfo", "  RAVI ", 50).content())).containsExactly("A1");
        assertThat(ids(service.activities("testfo", "brandx", 50).content())).containsExactly("A2");
        assertThat(ids(service.activities("testfo", "987654", 50).content())).containsExactly("A1");
        assertThat(ids(service.activities("testfo", "111222", 50).content())).containsExactly("A2");
        assertThat(ids(service.activities("testfo", "farmer field", 50).content()))
                .containsExactly("A2", "A1");
        assertThat(ids(service.activities("testfo", "retailer", 50).content())).containsExactly("A0");
        assertThat(service.activities("testfo", "zzz", 50).content()).isEmpty();

        assertThat(ids(service.activities("testfo", null, 1).content())).containsExactly("A2");
        assertThat(ids(service.activities("testfo", null, 0).content())).containsExactly("A2");
        assertThat(ids(service.activities("testfo", null, -3).content())).containsExactly("A2");
        assertThat(ids(service.activities("testfo", "farmer field", 1).content())).containsExactly("A2");
        assertThat(ids(service.activities("testfo", null, 999).content()))
                .containsExactly("A2", "A1", "A0");
    }

    @Test
    void detailReturnsOwnRowAndRejectsOtherUsersOrTenants() {
        givenFeature("testfo", false, "FT0028");

        MobileActivityHistoryDto.ActivityHistoryRow row = service.activity("testfo", "A1");
        assertThat(row.id()).isEqualTo("A1");
        assertThat(row.farmerName()).isEqualTo("Ravi");
        assertThat(row.expenseLinked()).isTrue();

        assertThat(service.activity("testfo", "A2").farmersCount()).isEqualTo(5);

        assertThatThrownBy(() -> service.activity("testfo", "A3"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("You do not have access to this activity.");
        assertThatThrownBy(() -> service.activity("testfo", "A4"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Activity not found.");
        assertThatThrownBy(() -> service.activity("testfo", "MISSING"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Activity not found.");
    }

    @Test
    void featureGateRequiresGrantedActivityFeature() {
        givenFeature("testfo", false, "FT0001");
        assertThatThrownBy(() -> service.activities("testfo", null, 50))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("The required feature is not enabled for this account.");
        assertThatThrownBy(() -> service.activity("testfo", "A1"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("The required feature is not enabled for this account.");

        givenFeature("testfo", true, "FT0028");
        assertThat(service.activities("testfo", null, 50).content()).hasSize(3);
        assertThat(service.activity("testfo", "A1").id()).isEqualTo("A1");
    }

    private static List<String> ids(List<MobileActivityHistoryDto.ActivityHistoryRow> rows) {
        return rows.stream().map(MobileActivityHistoryDto.ActivityHistoryRow::id).toList();
    }

    private void givenFeature(String username, boolean readOnly, String featureId) {
        when(rbacService.effectivePermissions(username)).thenReturn(new EffectivePermissionsDto(
                "U-" + username, username, "Test Fo", "RL000002", "Field Officer",
                "TE000001", "TENANT ONE", true, false, 1, 1,
                List.of(new RbacFeatureDto("F1", featureId, featureId, featureId,
                        "MO0001", "Mobile", true, true, readOnly, "ROLE"))));
    }

    private void user(String username, String tenantId) {
        jdbc.update("""
                INSERT INTO dbo.UserDetails
                (_id, UserName, FirstName, LastName, RoleId, RoleName, TenantId, TenantName, IsActive)
                VALUES (?, ?, 'Test', 'Fo', 'RL000002', 'Field Officer', ?, 'TENANT ONE', '1')
                """, "U-" + username, username, tenantId);
    }

    private void insertSimpleActivity(
            String id, String localId, String createdBy, String tenantId, String createdDate) {
        jdbc.update("""
                INSERT INTO dbo.GeneralActivities
                (_id, GeneralLocalId, Activity, ActivityValue, GeneralActivity, GeneralActivityValue,
                 GeneralActivityFarmerName, Status, CreatedBy, CreatedDate, TenantId)
                VALUES (?, ?, 'LC0043', 'Farmer Engagement', 'LKP0527', 'Farmer field visit',
                        'Simple Farmer', 'Completed', ?, ?, ?)
                """, id, localId, createdBy, createdDate, tenantId);
    }
}
