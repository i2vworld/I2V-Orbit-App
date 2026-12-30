package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileCorrectionDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidFilterException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@JdbcTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:mobile-correction-write;DB_CLOSE_DELAY=-1;MODE=MSSQLServer;NON_KEYWORDS=YEAR,MONTH,DATE,ROLE,VALUE,KEY",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:mobile-features-test-schema.sql"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(MobileCorrectionWriteService.class)
class MobileCorrectionWriteServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final String UTC_TIMESTAMP =
            "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}\\+0000";

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MobileCorrectionWriteService service;

    @MockitoBean
    private RbacService rbacService;

    @BeforeEach
    void seed() {
        jdbc.update("DELETE FROM dbo.AttendenceTickets");
        jdbc.update("DELETE FROM dbo.UserDetails");
        jdbc.update("""
                INSERT INTO dbo.UserDetails
                (_id, UserName, FirstName, LastName, RoleId, RoleName, TenantId, TenantName,
                 L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name,
                 SupervisorId, IsActive)
                VALUES ('U-testfo', 'testfo', 'Test', 'Fo', 'RL000002', 'Field Officer',
                        'TE000001', 'TENANT ONE', 'L1001', 'INDIA', 'L2001', 'SOUTH UNIT 1',
                        'L30002', 'BELLARY', 'L400002', 'BELLARY', 'L500001', 'VILLAGE ONE',
                        'sup1', '1')
                """);
    }

    @Test
    void submitCreatesNewOpenTicketMatchingCorrectionsListConventions() {
        givenFeature("testfo", false, "FT0036");
        LocalDate today = LocalDate.now(ZONE);

        MobileWorkspaceDto.MutationResult result = service.submit(
                "testfo", new MobileCorrectionDto.CreateRequest(today.toString(), "  Missed punch  "));

        assertThat(result.id()).isNotBlank();
        assertThat(result.message()).isEqualTo("Attendance correction request submitted successfully.");
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT * FROM dbo.AttendenceTickets WHERE _id = ?", result.id());
        assertThat(row.get("UserName")).isEqualTo("testfo");
        assertThat(row.get("UserFirstName")).isEqualTo("Test");
        assertThat(row.get("Date")).isEqualTo(today.toString());
        assertThat(row.get("Problem")).isEqualTo("Missed punch");
        assertThat(row.get("Status")).isEqualTo("New");
        assertThat(row.get("CreatedBy")).isEqualTo("testfo");
        assertThat((String) row.get("CreatedDate")).matches(UTC_TIMESTAMP);
        assertThat(row.get("UpdatedBy")).isEqualTo("testfo");
        assertThat((String) row.get("UpdatedDate")).matches(UTC_TIMESTAMP);
        assertThat(row.get("TenantId")).isEqualTo("TE000001");
        assertThat(row.get("L1Id")).isEqualTo("L1001");
        assertThat(row.get("L1Name")).isEqualTo("INDIA");
        assertThat(row.get("L2Id")).isEqualTo("L2001");
        assertThat(row.get("L3Id")).isEqualTo("L30002");
        assertThat(row.get("L4Id")).isEqualTo("L400002");
        assertThat(row.get("L5Id")).isEqualTo("L500001");
        assertThat(row.get("L5Name")).isEqualTo("VILLAGE ONE");
        // Attendance snapshot and approval columns stay empty for a new request.
        assertThat(row.get("AttendenceId")).isNull();
        assertThat(row.get("AttendenceLocalId")).isNull();
        assertThat(row.get("AttendenceStatus")).isNull();
        assertThat(row.get("ApprovedAttendenceStatus")).isNull();
        assertThat(row.get("ApprovedBy")).isNull();
        assertThat(row.get("ApprovedByFirstName")).isNull();
        assertThat(row.get("Remarks")).isNull();

        // The existing mobile corrections list scopes dbo.AttendenceTickets by UserName
        // (workspace filter lower(UserName) in allowedUsers) and counts/reads Status "New".
        List<String> visibleIds = jdbc.queryForList("""
                SELECT _id FROM dbo.AttendenceTickets
                WHERE LOWER(LTRIM(RTRIM(UserName))) IN ('testfo')
                  AND LTRIM(RTRIM(COALESCE(Status, ''))) = 'New'
                ORDER BY Date DESC, CreatedDate DESC, _id DESC
                """, String.class);
        assertThat(visibleIds).containsExactly(result.id());

        // Oldest allowed date: 60 days back is accepted.
        MobileWorkspaceDto.MutationResult boundary = service.submit(
                "testfo", new MobileCorrectionDto.CreateRequest(today.minusDays(60).toString(), "Old punch"));
        assertThat(jdbc.queryForObject(
                "SELECT Date FROM dbo.AttendenceTickets WHERE _id = ?", String.class, boundary.id()))
                .isEqualTo(today.minusDays(60).toString());
    }

    @Test
    void submitValidatesDateProblemAndFeatureGate() {
        LocalDate today = LocalDate.now(ZONE);
        long before = countTickets();

        givenFeature("testfo", false, "FT0036");
        assertThatThrownBy(() -> service.submit("testfo", null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Correction details are required.");
        assertThatThrownBy(() -> service.submit("testfo", new MobileCorrectionDto.CreateRequest(null, "Missed punch")))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Correction date is required.");
        assertThatThrownBy(() -> service.submit("testfo", new MobileCorrectionDto.CreateRequest("  ", "Missed punch")))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Correction date is required.");
        assertThatThrownBy(() -> service.submit("testfo", new MobileCorrectionDto.CreateRequest("30-12-2026", "Missed punch")))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Correction date must use yyyy-MM-dd.");
        assertThatThrownBy(() -> service.submit("testfo",
                new MobileCorrectionDto.CreateRequest(today.plusDays(1).toString(), "Missed punch")))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Correction date cannot be in the future.");
        assertThatThrownBy(() -> service.submit("testfo",
                new MobileCorrectionDto.CreateRequest(today.minusDays(61).toString(), "Missed punch")))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Correction date cannot be more than 60 days in the past.");
        assertThatThrownBy(() -> service.submit("testfo", new MobileCorrectionDto.CreateRequest(today.toString(), " ")))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Problem is required.");
        assertThatThrownBy(() -> service.submit("testfo", new MobileCorrectionDto.CreateRequest(today.toString(), "ab")))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Problem must be at least 3 characters.");
        assertThatThrownBy(() -> service.submit("testfo",
                new MobileCorrectionDto.CreateRequest(today.toString(), "x".repeat(1001))))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Problem cannot exceed 1000 characters.");
        assertThat(countTickets()).isEqualTo(before);

        givenFeature("testfo", true, "FT0036");
        assertThatThrownBy(() -> service.submit("testfo",
                new MobileCorrectionDto.CreateRequest(today.toString(), "Missed punch")))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("This feature is read-only for this account.");
        assertThat(countTickets()).isEqualTo(before);

        givenFeature("testfo", false, "FT0001");
        assertThatThrownBy(() -> service.submit("testfo",
                new MobileCorrectionDto.CreateRequest(today.toString(), "Missed punch")))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("The required feature is not enabled for this account.");
        assertThat(countTickets()).isEqualTo(before);

        givenFeature("testfo", false, "FT0036");
        MobileWorkspaceDto.MutationResult result = service.submit("testfo",
                new MobileCorrectionDto.CreateRequest(today.toString(), "x".repeat(1000)));
        assertThat(result.id()).isNotBlank();
        assertThat(countTickets()).isEqualTo(before + 1);
    }

    private void givenFeature(String username, boolean readOnly, String featureId) {
        when(rbacService.effectivePermissions(username)).thenReturn(new EffectivePermissionsDto(
                "U-" + username, username, "Test Fo", "RL000002", "Field Officer",
                "TE000001", "TENANT ONE", true, false, 1, 1,
                List.of(new RbacFeatureDto("F1", featureId, featureId, featureId,
                        "MO0001", "Mobile", true, true, readOnly, "ROLE"))));
    }

    private long countTickets() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM dbo.AttendenceTickets", Long.class);
        return count == null ? 0 : count;
    }
}
