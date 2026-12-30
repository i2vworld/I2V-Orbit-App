package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileGrowersDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.security.WorkspaceAccess;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@JdbcTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:mobile-growers;DB_CLOSE_DELAY=-1;MODE=MSSQLServer;NON_KEYWORDS=YEAR,MONTH,DATE,ROLE,VALUE,KEY",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:mobile-features-test-schema.sql"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(MobileGrowersService.class)
class MobileGrowersServiceTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MobileGrowersService service;

    @MockitoBean
    private RbacService rbacService;

    @BeforeEach
    void seed() {
        jdbc.update("DELETE FROM dbo.Demos");
        jdbc.update("DELETE FROM dbo.SeedDemos");
        jdbc.update("DELETE FROM dbo.UserDetails");
        user("testfo");
        user("other");
        user("admin");

        // Ravi: same grower key across a CP demo and a Seed demo.
        demo("Demos", "D1", "Ravi", "9998887776", "g1", "COTTON",
                "2026-07-28T03:27:02.583+0000", "Shahapur", null,
                "{\"BrandName\":\"BrandA\",\"Village\":\"Village One\"}", "testfo", "TE000001");
        demo("SeedDemos", "S1", "Ravi", "9998887776", "g1", "MAIZE",
                "2026-08-05T03:27:02.583+0000", "Shahapur", "",
                "{\"BrandName\":\"BrandB\"}", "TESTFO", "TE000001");
        // Meena: no local id, mobile only in JsonData, brand "Select" becomes Unbranded, legacy blank tenant.
        demo("Demos", "D2", "Meena", null, null, "PADDY",
                "2026-06-01T00:00:00.000+0000", "Makthal", "Village Two",
                "{\"FarmerMobile\":\"7777777777\",\"BrandName\":\"Select\"}", "testfo", "");
        // Solo: grower key falls back to the farmer name; no crop/brand/village JSON.
        demo("Demos", "D3", "Solo", null, null, null,
                "2026-05-01T00:00:00.000+0000", "X", null, null, "testfo", "TE000001");
        // Another employee in the same tenant.
        demo("Demos", "D4", "Hidden", "1112223334", "g4", "RICE",
                "2026-09-01T00:00:00.000+0000", "Y", "Village Four",
                "{\"BrandName\":\"BrandD\"}", "other", "TE000001");
        // Same employee name but a different tenant.
        demo("Demos", "D5", "Foreign", "555", "g5", "RICE",
                "2026-09-02T00:00:00.000+0000", "Z", "Village Five",
                "{\"BrandName\":\"BrandE\"}", "testfo", "TE000002");
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aggregatesGrowersLikeWebDemoSummaryAndScopesToUserWorkspace() {
        workspace("testfo", false);
        givenFeature("testfo", false, "FT0007");

        MobileGrowersDto.GrowerPage page = service.growers("testfo", null, 100);

        assertThat(page.content()).extracting(MobileGrowersDto.GrowerRow::id)
                .containsExactly("g1", "7777777777", "Solo");
        MobileGrowersDto.GrowerRow ravi = page.content().get(0);
        assertThat(ravi.name()).isEqualTo("Ravi");
        assertThat(ravi.mobile()).isEqualTo("9998887776");
        assertThat(ravi.village()).isEqualTo("Village One");
        assertThat(ravi.crop()).isEqualTo("COTTON, MAIZE");
        assertThat(ravi.brand()).isEqualTo("BrandA, BrandB");
        assertThat(ravi.demoCount()).isEqualTo(2);
        assertThat(ravi.lastDemoDate()).isEqualTo("2026-08-05");

        MobileGrowersDto.GrowerRow meena = page.content().get(1);
        assertThat(meena.name()).isEqualTo("Meena");
        assertThat(meena.mobile()).isEqualTo("7777777777");
        assertThat(meena.village()).isEqualTo("Village Two");
        assertThat(meena.crop()).isEqualTo("PADDY");
        assertThat(meena.brand()).isEqualTo("Unbranded");
        assertThat(meena.demoCount()).isEqualTo(1);
        assertThat(meena.lastDemoDate()).isEqualTo("2026-06-01");

        MobileGrowersDto.GrowerRow solo = page.content().get(2);
        assertThat(solo.name()).isEqualTo("Solo");
        assertThat(solo.mobile()).isNull();
        assertThat(solo.village()).isEqualTo("X");
        assertThat(solo.crop()).isEmpty();
        assertThat(solo.brand()).isEqualTo("Unbranded");
        assertThat(solo.demoCount()).isEqualTo(1);
        assertThat(solo.lastDemoDate()).isEqualTo("2026-05-01");
    }

    @Test
    void searchFiltersByDisplayedFieldsBeforeLimitingAndClampsLimit() {
        workspace("testfo", false);
        givenFeature("testfo", false, "FT0007");

        assertThat(service.growers("testfo", "  RAVI ", 100).content())
                .extracting(MobileGrowersDto.GrowerRow::id).containsExactly("g1");
        assertThat(service.growers("testfo", "999888", 100).content())
                .extracting(MobileGrowersDto.GrowerRow::id).containsExactly("g1");
        assertThat(service.growers("testfo", "village two", 100).content())
                .extracting(MobileGrowersDto.GrowerRow::id).containsExactly("7777777777");
        assertThat(service.growers("testfo", "maize", 100).content())
                .extracting(MobileGrowersDto.GrowerRow::id).containsExactly("g1");
        assertThat(service.growers("testfo", "brandb", 100).content())
                .extracting(MobileGrowersDto.GrowerRow::id).containsExactly("g1");
        assertThat(service.growers("testfo", "zzz", 100).content()).isEmpty();

        // Filtering happens before the limit: Solo matches even with limit 1.
        assertThat(service.growers("testfo", "solo", 1).content())
                .extracting(MobileGrowersDto.GrowerRow::id).containsExactly("Solo");

        assertThat(service.growers("testfo", null, 100).content())
                .extracting(MobileGrowersDto.GrowerRow::id)
                .containsExactly("g1", "7777777777", "Solo");
        assertThat(service.growers("testfo", null, 2).content())
                .extracting(MobileGrowersDto.GrowerRow::id).containsExactly("g1", "7777777777");
        assertThat(service.growers("testfo", null, 0).content())
                .extracting(MobileGrowersDto.GrowerRow::id).containsExactly("g1");
        assertThat(service.growers("testfo", null, -5).content()).hasSize(1);
        assertThat(service.growers("testfo", null, 9999).content()).hasSize(3);
    }

    @Test
    void adminWorkspaceSeesOtherEmployeesButNotOtherTenants() {
        workspace("admin", true);
        givenFeature("admin", false, "FT0007");

        MobileGrowersDto.GrowerPage page = service.growers("admin", null, 100);

        assertThat(page.content()).extracting(MobileGrowersDto.GrowerRow::id)
                .containsExactly("g1", "g4", "7777777777", "Solo");
        assertThat(page.content().get(1).name()).isEqualTo("Hidden");
        assertThat(page.content().get(1).village()).isEqualTo("Village Four");
        assertThat(service.growers("admin", "hidden", 100).content())
                .extracting(MobileGrowersDto.GrowerRow::id).containsExactly("g4");
        assertThat(service.growers("admin", "foreign", 100).content()).isEmpty();
    }

    @Test
    void featureGateRequiresGrantedGrowersFeature() {
        workspace("testfo", false);
        givenFeature("testfo", false, "FT0001");
        assertThatThrownBy(() -> service.growers("testfo", null, 100))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("The required feature is not enabled for this account.");

        // Read-only grants still allow the read-only directory.
        givenFeature("testfo", true, "FT0007");
        assertThat(service.growers("testfo", null, 100).content()).hasSize(3);
    }

    private void workspace(String username, boolean admin) {
        WorkspaceAccess access = admin
                ? WorkspaceAccess.admin(username)
                : WorkspaceAccess.employee(username);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(access, "token", List.of()));
    }

    private void givenFeature(String username, boolean readOnly, String featureId) {
        when(rbacService.effectivePermissions(username)).thenReturn(new EffectivePermissionsDto(
                "U-" + username, username, "Test Fo", "RL000002", "Field Officer",
                "TE000001", "TENANT ONE", true, false, 1, 1,
                List.of(new RbacFeatureDto("F1", featureId, featureId, featureId,
                        "MO0001", "Mobile", true, true, readOnly, "ROLE"))));
    }

    private void user(String username) {
        jdbc.update("""
                INSERT INTO dbo.UserDetails
                (_id, UserName, FirstName, LastName, RoleId, RoleName, TenantId, TenantName, IsActive)
                VALUES (?, ?, 'Test', 'Fo', 'RL000002', 'Field Officer', 'TE000001', 'TENANT ONE', '1')
                """, "U-" + username, username);
    }

    private void demo(
            String table,
            String id,
            String farmer,
            String mobile,
            String localId,
            String crop,
            String createdDate,
            String l5Name,
            String village,
            String json,
            String createdBy,
            String tenantId) {
        jdbc.update("""
                INSERT INTO dbo.%s
                (_id, FarmerName, FarmerMobile, FarmerLocalId, CropValue, TotalAcres,
                 DateOfDemoActivity, CreatedDate, L5Name, Village, JsonData, CreatedBy, TenantId)
                VALUES (?, ?, ?, ?, ?, '1', NULL, ?, ?, ?, ?, ?, ?)
                """.formatted(table),
                id, farmer, mobile, localId, crop, createdDate, l5Name, village, json, createdBy, tenantId);
    }
}
