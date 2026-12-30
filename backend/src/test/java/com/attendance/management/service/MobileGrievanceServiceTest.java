package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileGrievanceDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.exception.InvalidFilterException;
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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@JdbcTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:mobile-grievance;DB_CLOSE_DELAY=-1;MODE=MSSQLServer;NON_KEYWORDS=YEAR,MONTH,DATE,ROLE,VALUE,KEY",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:mobile-features-test-schema.sql"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(MobileGrievanceService.class)
class MobileGrievanceServiceTest {

    private static final String UTC_TIMESTAMP =
            "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}\\+0000";

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MobileGrievanceService service;

    @MockitoBean
    private RbacService rbacService;

    @BeforeEach
    void seed() {
        jdbc.update("DELETE FROM dbo.Grievance");
        jdbc.update("DELETE FROM dbo.UserDetails");
        user("testfo", "Test", "Fo", "sup1");
        user("other", "Other", "User", "sup1");
    }

    @Test
    void listReturnsOwnRowsNewestFirstAndFiltersByStatus() {
        givenFeature("testfo", "TE000001", false, "FT0100");
        insertGrievance("G1", "testfo", "testfo", "0", "TE000001",
                "2026-12-01T10:00:00.000+0000", "Payroll", "Salary delay", "MEDIUM", null);
        insertGrievance("G2", " TESTFO ", "TESTFO", "2", "TE000001",
                "2026-12-03T10:00:00.000+0000", "Travel", "Claim pending", "HIGH", "Fixed");
        insertGrievance("G3", "other", "other", "0", "TE000001",
                "2026-12-04T10:00:00.000+0000", "Payroll", "Other user", "LOW", null);
        insertGrievance("G4", "testfo", "testfo", "0", "TE000002",
                "2026-12-05T10:00:00.000+0000", "Payroll", "Other tenant", "LOW", null);

        MobileGrievanceDto.GrievancePage page = service.grievances("testfo", null);

        assertThat(page.content()).extracting(MobileGrievanceDto.GrievanceRow::id)
                .containsExactly("G2", "G1");
        MobileGrievanceDto.GrievanceRow newest = page.content().get(0);
        assertThat(newest.category()).isEqualTo("Travel");
        assertThat(newest.subject()).isEqualTo("Claim pending");
        assertThat(newest.description()).isEqualTo("Description for G2");
        assertThat(newest.priority()).isEqualTo("HIGH");
        assertThat(newest.status()).isEqualTo("2");
        assertThat(newest.statusLabel()).isEqualTo("Resolved");
        assertThat(newest.resolutionRemarks()).isEqualTo("Fixed");
        assertThat(newest.createdAt()).isEqualTo("2026-12-03T10:00:00.000+0000");
        assertThat(newest.updatedAt()).isEqualTo("2026-12-03T10:00:00.000+0000");
        MobileGrievanceDto.GrievanceRow older = page.content().get(1);
        assertThat(older.statusLabel()).isEqualTo("Open");
        assertThat(older.resolutionRemarks()).isNull();

        assertThat(service.grievances("testfo", " 0 ").content())
                .extracting(MobileGrievanceDto.GrievanceRow::id).containsExactly("G1");
        assertThat(service.grievances("testfo", "1").content()).isEmpty();
        assertThat(service.grievances("testfo", "3").content()).isEmpty();
        assertThat(service.grievances("testfo", " ").content()).hasSize(2);

        assertThatThrownBy(() -> service.grievances("testfo", "9"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Status must be one of 0, 1, 2 or 3.");

        assertThat(MobileGrievanceService.statusLabel("1")).isEqualTo("In Review");
        assertThat(MobileGrievanceService.statusLabel("3")).isEqualTo("Closed");
        assertThat(MobileGrievanceService.statusLabel("")).isEqualTo("Unknown");
    }

    @Test
    void createValidatesAndStoresGrievance() {
        givenFeature("testfo", "TE000001", false, "FT0100");

        MobileWorkspaceDto.MutationResult result = service.create("testfo",
                new MobileGrievanceDto.GrievanceCreateRequest(
                        "  Payroll ", " Salary delay ", " Not credited for two months ", "high"));

        assertThat(result.id()).isNotBlank();
        assertThat(result.message()).isEqualTo("Grievance submitted successfully.");
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT * FROM dbo.Grievance WHERE _id = ?", result.id());
        assertThat(row.get("UserName")).isEqualTo("testfo");
        assertThat(row.get("EmployeeName")).isEqualTo("Test Fo");
        assertThat(row.get("Category")).isEqualTo("Payroll");
        assertThat(row.get("Subject")).isEqualTo("Salary delay");
        assertThat(row.get("Description")).isEqualTo("Not credited for two months");
        assertThat(row.get("Priority")).isEqualTo("HIGH");
        assertThat(row.get("Status")).isEqualTo("0");
        assertThat(row.get("ResolutionRemarks")).isNull();
        assertThat(row.get("SupervisorUserName")).isEqualTo("sup1");
        assertThat(row.get("CreatedBy")).isEqualTo("testfo");
        assertThat(row.get("UpdatedBy")).isEqualTo("testfo");
        assertThat((String) row.get("CreatedDate")).matches(UTC_TIMESTAMP);
        assertThat(row.get("UpdatedDate")).isEqualTo(row.get("CreatedDate"));
        assertThat((String) row.get("GrievanceLocalId"))
                .matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
        assertThat(row.get("TenantId")).isEqualTo("TE000001");
        assertThat(row.get("TenantName")).isEqualTo("TENANT ONE");
        assertThat(row.get("L1Id")).isEqualTo("L1001");
        assertThat(row.get("L1Name")).isEqualTo("INDIA");
        assertThat(row.get("L2Id")).isEqualTo("L2001");
        assertThat(row.get("L3Id")).isEqualTo("L30002");
        assertThat(row.get("L4Id")).isEqualTo("L400002");
        assertThat(row.get("L5Id")).isEqualTo("L500001");
        assertThat(row.get("L5Name")).isEqualTo("VILLAGE ONE");

        MobileGrievanceDto.GrievanceRow detail = service.grievance("testfo", result.id());
        assertThat(detail.id()).isEqualTo(result.id());
        assertThat(detail.category()).isEqualTo("Payroll");
        assertThat(detail.subject()).isEqualTo("Salary delay");
        assertThat(detail.description()).isEqualTo("Not credited for two months");
        assertThat(detail.priority()).isEqualTo("HIGH");
        assertThat(detail.status()).isEqualTo("0");
        assertThat(detail.statusLabel()).isEqualTo("Open");
        assertThat(detail.resolutionRemarks()).isNull();
        assertThat(detail.createdAt()).matches(UTC_TIMESTAMP);
        assertThat(detail.updatedAt()).isEqualTo(detail.createdAt());

        MobileWorkspaceDto.MutationResult defaultPriority = service.create("testfo",
                new MobileGrievanceDto.GrievanceCreateRequest("Travel", "Cab", "Not paid", " "));
        assertThat(jdbc.queryForObject(
                "SELECT Priority FROM dbo.Grievance WHERE _id = ?", String.class, defaultPriority.id()))
                .isEqualTo("MEDIUM");
    }

    @Test
    void createRejectsMissingRequiredFieldsOversizedTextAndInvalidPriority() {
        givenFeature("testfo", "TE000001", false, "FT0100");
        long before = countGrievances();

        assertThatThrownBy(() -> service.create("testfo", null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Grievance details are required.");
        assertThatThrownBy(() -> service.create("testfo", request(" ", "Subject", "Description", null)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Category is required.");
        assertThatThrownBy(() -> service.create("testfo", request("x".repeat(101), "Subject", "Description", null)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Category cannot exceed 100 characters.");
        assertThatThrownBy(() -> service.create("testfo", request("Category", " ", "Description", null)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Subject is required.");
        assertThatThrownBy(() -> service.create("testfo", request("Category", "x".repeat(201), "Description", null)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Subject cannot exceed 200 characters.");
        assertThatThrownBy(() -> service.create("testfo", request("Category", "Subject", "", null)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Description is required.");
        assertThatThrownBy(() -> service.create("testfo", request("Category", "Subject", "x".repeat(4001), null)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Description cannot exceed 4000 characters.");
        assertThatThrownBy(() -> service.create("testfo", request("Category", "Subject", "Description", "URGENT")))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Priority must be LOW, MEDIUM or HIGH.");
        assertThat(countGrievances()).isEqualTo(before);

        MobileWorkspaceDto.MutationResult boundary = service.create("testfo",
                request("c".repeat(100), "s".repeat(200), "d".repeat(4000), "low"));
        assertThat(boundary.id()).isNotBlank();
        assertThat(jdbc.queryForObject(
                "SELECT Priority FROM dbo.Grievance WHERE _id = ?", String.class, boundary.id()))
                .isEqualTo("LOW");
    }

    @Test
    void featureGateRequiresGrantedFeatureAndWriteForCreate() {
        givenFeature("testfo", "TE000001", false, "FT0001");
        assertThatThrownBy(() -> service.grievances("testfo", null))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("The required feature is not enabled for this account.");
        assertThatThrownBy(() -> service.create("testfo", request("Category", "Subject", "Description", null)))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("The required feature is not enabled for this account.");
        assertThatThrownBy(() -> service.grievance("testfo", "G1"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("The required feature is not enabled for this account.");

        givenFeature("testfo", "TE000001", true, "FT0100");
        assertThat(service.grievances("testfo", null).content()).isEmpty();
        assertThatThrownBy(() -> service.create("testfo", request("Category", "Subject", "Description", null)))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("This feature is read-only for this account.");
        assertThat(countGrievances()).isZero();

        when(rbacService.effectivePermissions("inactive")).thenReturn(new EffectivePermissionsDto(
                "U-inactive", "inactive", "Inactive User", "RL000002", "Field Officer",
                "TE000001", "TENANT ONE", false, false, 1, 1,
                List.of(new RbacFeatureDto("F1", "FT0100", "GRIEVANCE", "Grievance",
                        "MO0001", "Mobile", true, true, false, "ROLE"))));
        assertThatThrownBy(() -> service.grievances("inactive", null))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void detailReturnsOwnRowAndRejectsOtherUsersOrTenants() {
        givenFeature("testfo", "TE000001", false, "FT0100");
        insertGrievance("G1", "testfo", "testfo", "1", "TE000001",
                "2026-12-01T10:00:00.000+0000", "Payroll", "Mine", "MEDIUM", "Looking into it");
        insertGrievance("G2", "other", "other", "0", "TE000001",
                "2026-12-02T10:00:00.000+0000", "Payroll", "Theirs", "LOW", null);
        insertGrievance("G3", "testfo", "testfo", "0", "TE000002",
                "2026-12-03T10:00:00.000+0000", "Payroll", "Other tenant", "LOW", null);

        MobileGrievanceDto.GrievanceRow row = service.grievance("testfo", "G1");
        assertThat(row.id()).isEqualTo("G1");
        assertThat(row.status()).isEqualTo("1");
        assertThat(row.statusLabel()).isEqualTo("In Review");
        assertThat(row.resolutionRemarks()).isEqualTo("Looking into it");

        assertThatThrownBy(() -> service.grievance("testfo", "G2"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("You do not have access to this grievance.");
        assertThatThrownBy(() -> service.grievance("testfo", "G3"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Grievance not found.");
        assertThatThrownBy(() -> service.grievance("testfo", "MISSING"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Grievance not found.");
    }

    private static MobileGrievanceDto.GrievanceCreateRequest request(
            String category, String subject, String description, String priority) {
        return new MobileGrievanceDto.GrievanceCreateRequest(category, subject, description, priority);
    }

    private void givenFeature(String username, String tenantId, boolean readOnly, String featureId) {
        when(rbacService.effectivePermissions(username)).thenReturn(new EffectivePermissionsDto(
                "U-" + username, username, "Test Fo", "RL000002", "Field Officer",
                tenantId, tenantId.equals("TE000001") ? "TENANT ONE" : "TENANT TWO",
                true, false, 1, 1,
                List.of(new RbacFeatureDto("F1", featureId, featureId, featureId,
                        "MO0001", "Mobile", true, true, readOnly, "ROLE"))));
    }

    private void user(String username, String firstName, String lastName, String supervisorId) {
        jdbc.update("""
                INSERT INTO dbo.UserDetails
                (_id, UserName, FirstName, LastName, RoleId, RoleName, TenantId, TenantName,
                 L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name,
                 SupervisorId, IsActive)
                VALUES (?, ?, ?, ?, 'RL000002', 'Field Officer', 'TE000001', 'TENANT ONE',
                        'L1001', 'INDIA', 'L2001', 'SOUTH UNIT 1', 'L30002', 'BELLARY',
                        'L400002', 'BELLARY', 'L500001', 'VILLAGE ONE', ?, '1')
                """, "U-" + username, username, firstName, lastName, supervisorId);
    }

    private void insertGrievance(
            String id,
            String userName,
            String createdBy,
            String status,
            String tenantId,
            String createdDate,
            String category,
            String subject,
            String priority,
            String resolutionRemarks) {
        jdbc.update("""
                INSERT INTO dbo.Grievance
                (_id, GrievanceLocalId, UserName, EmployeeName, Category, Subject, Description,
                 Priority, Status, ResolutionRemarks, SupervisorUserName, CreatedBy, CreatedDate,
                 UpdatedBy, UpdatedDate, TenantId, TenantName)
                VALUES (?, ?, ?, 'Employee', ?, ?, ?, ?, ?, ?, 'sup1', ?, ?, ?, ?, ?, 'TENANT')
                """, id, "LOC-" + id, userName, category, subject, "Description for " + id,
                priority, status, resolutionRemarks, createdBy, createdDate, createdBy, createdDate, tenantId);
    }

    private long countGrievances() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM dbo.Grievance", Long.class);
        return count == null ? 0 : count;
    }
}
