package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileLeaveApprovalDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.exception.ResourceNotFoundException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
        "spring.datasource.url=jdbc:h2:mem:mobile-leave-approval;DB_CLOSE_DELAY=-1;MODE=MSSQLServer;NON_KEYWORDS=YEAR,MONTH,DATE,ROLE,VALUE,KEY",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:mobile-features-test-schema.sql"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(MobileLeaveApprovalService.class)
class MobileLeaveApprovalServiceTest {

    private static final String UTC_TIMESTAMP =
            "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}\\+0000";

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MobileLeaveApprovalService service;

    @MockitoBean
    private RbacService rbacService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void seed() {
        jdbc.update("DELETE FROM dbo.Leaves");
        jdbc.update("DELETE FROM dbo.UserDetails");
        user("sup", "Sup", "Er");
        user("emp", "Emp", "Loyee");
    }

    @Test
    void approvalsListVisibleTenantPendingOthersNewestFirst() {
        givenFeature("sup", false, "FT0006");
        insertLeave("L1", "emp", "Emp Loyee", "Field Officer", "24-12-2026", "24-12-2026",
                "Casual Leave", "0", "Need leave", "[]", "TE000001", "2026-12-18T10:00:00.000+0000");
        insertLeave("L2", "emp2", "Emp Two", "Supervisor", "20-12-2026", "21-12-2026",
                "Vacation", "1", null, "[]", "", "2026-12-19T10:00:00.000+0000");
        insertLeave("L3", "emp3", "Emp Three", "Field Officer", "22-12-2026", "22-12-2026",
                "Sick Leave", "2", "Flu", null, null, "2026-12-20T10:00:00.000+0000");
        // Excluded: finance approved, rejected, own rows, other tenant.
        insertLeave("L4", "emp", "Emp Loyee", "Field Officer", "24-12-2026", "24-12-2026",
                "Casual Leave", "3", null, "[]", "TE000001", "2026-12-21T10:00:00.000+0000");
        insertLeave("L5", "emp", "Emp Loyee", "Field Officer", "24-12-2026", "24-12-2026",
                "Casual Leave", "4", null, "[]", "TE000001", "2026-12-22T10:00:00.000+0000");
        insertLeave("L6", "sup", "Sup Er", "Supervisor", "24-12-2026", "24-12-2026",
                "Own leave", "0", null, "[]", "TE000001", "2026-12-23T10:00:00.000+0000");
        insertLeave("L7", "emp", "Emp Other Tenant", "Field Officer", "24-12-2026", "24-12-2026",
                "Casual Leave", "0", null, "[]", "TE000002", "2026-12-24T10:00:00.000+0000");
        insertLeave("L8", " SUP ", "Sup Er", "Supervisor", "24-12-2026", "24-12-2026",
                "Own leave padded", "0", null, "[]", "TE000001", "2026-12-25T10:00:00.000+0000");

        MobileLeaveApprovalDto.ApprovalPage page = service.approvals("sup");

        assertThat(page.content()).extracting(MobileLeaveApprovalDto.ApprovalRow::id)
                .containsExactly("L3", "L2", "L1");

        MobileLeaveApprovalDto.ApprovalRow pending = page.content().get(2);
        assertThat(pending.userName()).isEqualTo("emp");
        assertThat(pending.employeeName()).isEqualTo("Emp Loyee");
        assertThat(pending.roleName()).isEqualTo("Field Officer");
        assertThat(pending.fromDate()).isEqualTo("2026-12-24");
        assertThat(pending.toDate()).isEqualTo("2026-12-24");
        assertThat(pending.purpose()).isEqualTo("Casual Leave");
        assertThat(pending.status()).isEqualTo("0");
        assertThat(pending.statusLabel()).isEqualTo("Pending");
        assertThat(pending.remarks()).isEqualTo("Need leave");
        assertThat(pending.createdAt()).isEqualTo("2026-12-18T10:00:00.000+0000");

        MobileLeaveApprovalDto.ApprovalRow supervisorApproved = page.content().get(1);
        assertThat(supervisorApproved.fromDate()).isEqualTo("2026-12-20");
        assertThat(supervisorApproved.toDate()).isEqualTo("2026-12-21");
        assertThat(supervisorApproved.status()).isEqualTo("1");
        assertThat(supervisorApproved.statusLabel()).isEqualTo("Supervisor approved");
        assertThat(supervisorApproved.remarks()).isNull();

        MobileLeaveApprovalDto.ApprovalRow omApproved = page.content().get(0);
        assertThat(omApproved.status()).isEqualTo("2");
        assertThat(omApproved.statusLabel()).isEqualTo("OM approved");
        assertThat(omApproved.remarks()).isEqualTo("Flu");

        assertThat(MobileLeaveApprovalService.statusLabel("3")).isEqualTo("Finance approved");
        assertThat(MobileLeaveApprovalService.statusLabel("4")).isEqualTo("Rejected");
        assertThat(MobileLeaveApprovalService.statusLabel("")).isEqualTo("Unknown");
    }

    @Test
    void approveAdvancesStageAndAppendsHistory() throws Exception {
        givenFeature("sup", false, "FT0006");
        insertLeave("L10", "emp", "Emp Loyee", "Field Officer", "24-12-2026", "24-12-2026",
                "Casual Leave", "0", "Need leave", "[]", "TE000001", "2026-12-18T10:00:00.000+0000");

        MobileWorkspaceDto.MutationResult first = service.approve("sup", "L10", "  Looks good  ");

        assertThat(first.id()).isEqualTo("L10");
        assertThat(first.message()).isEqualTo("Leave approved successfully.");
        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM dbo.Leaves WHERE _id = 'L10'");
        assertThat(row.get("LeaveStatus")).isEqualTo("1");
        assertThat(row.get("ApprovedBy")).isEqualTo("sup");
        assertThat(row.get("ApprovedFirstName")).isEqualTo("Sup Er");
        assertThat((String) row.get("ApprovedDate")).matches(UTC_TIMESTAMP);
        assertThat(row.get("ApprovalRemarks")).isEqualTo("Looks good");
        assertThat(row.get("UpdatedBy")).isEqualTo("sup");
        assertThat((String) row.get("UpdatedDate")).matches(UTC_TIMESTAMP);

        JsonNode history = objectMapper.readTree((String) row.get("LeaveApprovedHistory"));
        assertThat(history.isArray()).isTrue();
        assertThat(history).hasSize(1);
        JsonNode entry = history.get(0);
        assertThat(entry.path("LeaveStatus").asInt()).isEqualTo(1);
        assertThat(entry.path("ApprovedBy").asText()).isEqualTo("sup");
        assertThat(entry.path("ApprovedFirstName").asText()).isEqualTo("Sup Er");
        assertThat(entry.path("ApprovedDate").asText()).isEqualTo(row.get("ApprovedDate"));
        assertThat(entry.path("ApprovalRemarks").asText()).isEqualTo("Looks good");

        MobileWorkspaceDto.MutationResult second = service.approve("sup", "L10", "");
        assertThat(second.message()).isEqualTo("Leave approved successfully.");
        Map<String, Object> row2 = jdbc.queryForMap("SELECT * FROM dbo.Leaves WHERE _id = 'L10'");
        assertThat(row2.get("LeaveStatus")).isEqualTo("2");
        assertThat(row2.get("ApprovalRemarks")).isEqualTo("");
        JsonNode history2 = objectMapper.readTree((String) row2.get("LeaveApprovedHistory"));
        assertThat(history2).hasSize(2);
        assertThat(history2.get(0).path("LeaveStatus").asInt()).isEqualTo(1);
        assertThat(history2.get(0).path("ApprovalRemarks").asText()).isEqualTo("Looks good");
        assertThat(history2.get(1).path("LeaveStatus").asInt()).isEqualTo(2);
        assertThat(history2.get(1).path("ApprovalRemarks").asText()).isEmpty();

        MobileWorkspaceDto.MutationResult third = service.approve("sup", "L10", null);
        assertThat(third.message()).isEqualTo("Leave approved successfully.");
        Map<String, Object> row3 = jdbc.queryForMap("SELECT * FROM dbo.Leaves WHERE _id = 'L10'");
        assertThat(row3.get("LeaveStatus")).isEqualTo("3");
        JsonNode history3 = objectMapper.readTree((String) row3.get("LeaveApprovedHistory"));
        assertThat(history3).hasSize(3);
        assertThat(history3.get(2).path("LeaveStatus").asInt()).isEqualTo(3);

        assertThatThrownBy(() -> service.approve("sup", "L10", "again"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Only pending leave requests can be reviewed.");
        assertThatThrownBy(() -> service.reject("sup", "L10", "no"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Only pending leave requests can be reviewed.");
    }

    @Test
    void approvePreservesExistingHistoryEntriesAndRejectStartsFreshWhenInvalid() throws Exception {
        givenFeature("sup", false, "FT0006");
        String existing = "[{\"ApprovedBy\":\"Prev\",\"ApprovedFirstName\":\"Prev User\","
                + "\"ApprovedDate\":\"2026-12-01T00:00:00.000+0000\",\"LeaveStatus\":1,"
                + "\"ApprovalRemarks\":\"\",\"WhatsAppMessageId\":\"wamid.X\"}]";
        insertLeave("L11", "emp", "Emp Loyee", "Field Officer", "24-12-2026", "24-12-2026",
                "Casual Leave", "1", "", existing, "TE000001", "2026-12-18T10:00:00.000+0000");

        service.approve("sup", "L11", "Stage two");
        JsonNode history = objectMapper.readTree(jdbc.queryForObject(
                "SELECT LeaveApprovedHistory FROM dbo.Leaves WHERE _id = 'L11'", String.class));
        assertThat(history).hasSize(2);
        assertThat(history.get(0).path("WhatsAppMessageId").asText()).isEqualTo("wamid.X");
        assertThat(history.get(0).path("LeaveStatus").asInt()).isEqualTo(1);
        assertThat(history.get(1).path("LeaveStatus").asInt()).isEqualTo(2);
        assertThat(history.get(1).path("ApprovalRemarks").asText()).isEqualTo("Stage two");
        assertThat(jdbc.queryForObject(
                "SELECT LeaveStatus FROM dbo.Leaves WHERE _id = 'L11'", String.class)).isEqualTo("2");

        insertLeave("L20", "emp", "Emp Loyee", "Field Officer", "24-12-2026", "24-12-2026",
                "Casual Leave", "1", "", "not-json", "", "2026-12-18T10:00:00.000+0000");
        MobileWorkspaceDto.MutationResult rejected = service.reject("sup", "L20", null);

        assertThat(rejected.id()).isEqualTo("L20");
        assertThat(rejected.message()).isEqualTo("Leave rejected successfully.");
        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM dbo.Leaves WHERE _id = 'L20'");
        assertThat(row.get("LeaveStatus")).isEqualTo("4");
        assertThat(row.get("ApprovedBy")).isEqualTo("sup");
        assertThat(row.get("ApprovedFirstName")).isEqualTo("Sup Er");
        assertThat(row.get("ApprovalRemarks")).isEqualTo("");
        assertThat(row.get("UpdatedBy")).isEqualTo("sup");
        JsonNode fresh = objectMapper.readTree((String) row.get("LeaveApprovedHistory"));
        assertThat(fresh).hasSize(1);
        assertThat(fresh.get(0).path("LeaveStatus").asInt()).isEqualTo(4);
        assertThat(fresh.get(0).path("ApprovedBy").asText()).isEqualTo("sup");
        assertThat(fresh.get(0).path("ApprovedFirstName").asText()).isEqualTo("Sup Er");
        assertThat(fresh.get(0).path("ApprovalRemarks").asText()).isEmpty();
        assertThat(fresh.get(0).path("ApprovedDate").asText()).matches(UTC_TIMESTAMP);
    }

    @Test
    void reviewValidatesFeatureOwnershipTenantStatusAndRemarks() {
        insertLeave("L30", "sup", "Sup Er", "Supervisor", "24-12-2026", "24-12-2026",
                "Own leave", "0", null, "[]", "TE000001", "2026-12-18T10:00:00.000+0000");
        insertLeave("L31", "emp", "Emp Other Tenant", "Field Officer", "24-12-2026", "24-12-2026",
                "Casual Leave", "0", null, "[]", "TE000002", "2026-12-18T10:00:00.000+0000");
        insertLeave("L32", "emp", "Emp Loyee", "Field Officer", "24-12-2026", "24-12-2026",
                "Casual Leave", "3", null, "[]", "TE000001", "2026-12-18T10:00:00.000+0000");
        insertLeave("L33", "emp", "Emp Loyee", "Field Officer", "24-12-2026", "24-12-2026",
                "Casual Leave", "0", null, "[]", "TE000001", "2026-12-18T10:00:00.000+0000");

        givenFeature("sup", false, "FT0001");
        assertThatThrownBy(() -> service.approvals("sup"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("The required feature is not enabled for this account.");
        assertThatThrownBy(() -> service.approve("sup", "L33", "ok"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("The required feature is not enabled for this account.");

        givenFeature("sup", true, "FT0006");
        assertThat(service.approvals("sup").content())
                .extracting(MobileLeaveApprovalDto.ApprovalRow::id).containsExactly("L33");
        assertThatThrownBy(() -> service.approve("sup", "L33", "ok"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("This feature is read-only for this account.");
        assertThatThrownBy(() -> service.reject("sup", "L33", "no"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("This feature is read-only for this account.");

        givenFeature("sup", false, "FT0006");
        assertThatThrownBy(() -> service.approve("sup", "L30", "ok"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("You cannot review your own leave request.");
        assertThatThrownBy(() -> service.reject("sup", "L30", "no"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("You cannot review your own leave request.");
        assertThatThrownBy(() -> service.approve("sup", "L31", "ok"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Leave request not found.");
        assertThatThrownBy(() -> service.approve("sup", "MISSING", "ok"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Leave request not found.");
        assertThatThrownBy(() -> service.approve("sup", "L32", "ok"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Only pending leave requests can be reviewed.");
        assertThatThrownBy(() -> service.reject("sup", "L32", "no"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Only pending leave requests can be reviewed.");
        assertThatThrownBy(() -> service.approve("sup", "L33", "x".repeat(501)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Remarks cannot exceed 500 characters.");
        assertThat(jdbc.queryForObject(
                "SELECT LeaveStatus FROM dbo.Leaves WHERE _id = 'L33'", String.class))
                .isEqualTo("0");

        MobileWorkspaceDto.MutationResult boundary = service.approve("sup", "L33", "x".repeat(500));
        assertThat(boundary.message()).isEqualTo("Leave approved successfully.");
        assertThat(jdbc.queryForObject(
                "SELECT ApprovalRemarks FROM dbo.Leaves WHERE _id = 'L33'", String.class)).hasSize(500);
    }

    private void givenFeature(String username, boolean readOnly, String featureId) {
        when(rbacService.effectivePermissions(username)).thenReturn(new EffectivePermissionsDto(
                "U-" + username, username, "Sup Er", "RL000003", "Supervisor",
                "TE000001", "TENANT ONE", true, false, 1, 1,
                List.of(new RbacFeatureDto("F1", featureId, featureId, featureId,
                        "MO0001", "Mobile", true, true, readOnly, "ROLE"))));
    }

    private void user(String username, String firstName, String lastName) {
        jdbc.update("""
                INSERT INTO dbo.UserDetails
                (_id, UserName, FirstName, LastName, RoleId, RoleName, TenantId, TenantName, IsActive)
                VALUES (?, ?, ?, ?, 'RL000003', 'Supervisor', 'TE000001', 'TENANT ONE', '1')
                """, "U-" + username, username, firstName, lastName);
    }

    private void insertLeave(
            String id,
            String userName,
            String employeeName,
            String roleName,
            String fromDate,
            String toDate,
            String purpose,
            String status,
            String remarks,
            String history,
            String tenantId,
            String createdDate) {
        jdbc.update("""
                INSERT INTO dbo.Leaves
                (_id, UserName, UserFirstName, RoleName, FromDate, ToDate, LeavePurpose,
                 LeaveStatus, Remarks, LeaveApprovedHistory, CreatedBy, CreatedDate, TenantId,
                 TenantName)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, userName, employeeName, roleName, fromDate, toDate, purpose,
                status, remarks, history, userName, createdDate, tenantId,
                tenantId == null || tenantId.isBlank() ? "" : "TENANT");
    }
}
