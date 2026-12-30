package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileCorrectionDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.exception.InvalidFilterException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/**
 * Mobile attendance correction submit (FT0036).
 *
 * <p>Inserts a new ticket into dbo.AttendenceTickets using the same
 * conventions as existing "New" rows read by the correction screen: Status
 * {@code New}, Date {@code yyyy-MM-dd}, UserName/CreatedBy/UpdatedBy = the
 * authenticated user, UserFirstName = first name, L1..L5 from the employee
 * directory and CreatedDate/UpdatedDate as UTC timestamps. The attendance
 * snapshot columns (AttendenceId, AttendenceLocalId, AttendenceStatus,
 * ApprovedAttendenceStatus, ApprovedBy, ApprovedByFirstName, Remarks) stay
 * NULL for a newly submitted request.</p>
 */
@Service
public class MobileCorrectionWriteService {

    static final String FEATURE_ID = "FT0036";
    static final String NEW_STATUS = "New";
    static final int MAX_PROBLEM = 1000;
    static final int MIN_PROBLEM = 3;
    static final int MAX_PAST_DAYS = 60;

    private final JdbcTemplate jdbc;
    private final MobileAccessSupport access;

    public MobileCorrectionWriteService(JdbcTemplate jdbc, RbacService rbacService) {
        this.jdbc = jdbc;
        this.access = new MobileAccessSupport(jdbc, rbacService);
    }

    @Transactional
    public MobileWorkspaceDto.MutationResult submit(
            String username, MobileCorrectionDto.CreateRequest request) {
        if (request == null) {
            throw new InvalidFilterException("Correction details are required.");
        }
        EffectivePermissionsDto permissions = access.requireFeature(username, FEATURE_ID, true);
        MobileAccessSupport.Actor actor = access.loadActor(username);
        String tenantId = MobileAccessSupport.resolveTenantId(permissions, actor);

        LocalDate date = parseDate(request.date());
        LocalDate today = LocalDate.now(MobileAccessSupport.ZONE);
        if (date.isAfter(today)) {
            throw new InvalidFilterException("Correction date cannot be in the future.");
        }
        if (ChronoUnit.DAYS.between(date, today) > MAX_PAST_DAYS) {
            throw new InvalidFilterException(
                    "Correction date cannot be more than 60 days in the past.");
        }
        String problem = MobileAccessSupport.trimToEmpty(request.problem());
        if (problem.isEmpty()) {
            throw new InvalidFilterException("Problem is required.");
        }
        if (problem.length() < MIN_PROBLEM) {
            throw new InvalidFilterException("Problem must be at least 3 characters.");
        }
        if (problem.length() > MAX_PROBLEM) {
            throw new InvalidFilterException("Problem cannot exceed 1000 characters.");
        }

        String id = MobileAccessSupport.newId();
        String now = MobileAccessSupport.now();
        String firstName = MobileAccessSupport.defaultIfBlank(actor.firstName(), actor.username());
        jdbc.update("""
                INSERT INTO dbo.AttendenceTickets
                (_id, UserName, UserFirstName, Date, Problem, Status, CreatedBy, CreatedDate,
                 UpdatedBy, UpdatedDate, L1Id, L1Name, L2Id, L2Name, L3Id, L3Name,
                 L4Id, L4Name, L5Id, L5Name, TenantId)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id, actor.username(), firstName, date.format(MobileAccessSupport.API_DATE),
                problem, NEW_STATUS, actor.username(), now, actor.username(), now,
                actor.l1Id(), actor.l1Name(), actor.l2Id(), actor.l2Name(),
                actor.l3Id(), actor.l3Name(), actor.l4Id(), actor.l4Name(),
                actor.l5Id(), actor.l5Name(), tenantId);
        return new MobileWorkspaceDto.MutationResult(
                id, "Attendance correction request submitted successfully.");
    }

    private static LocalDate parseDate(String value) {
        String normalized = MobileAccessSupport.trimToEmpty(value);
        if (normalized.isEmpty()) {
            throw new InvalidFilterException("Correction date is required.");
        }
        try {
            return LocalDate.parse(normalized, MobileAccessSupport.API_DATE);
        } catch (DateTimeParseException ex) {
            throw new InvalidFilterException("Correction date must use yyyy-MM-dd.");
        }
    }
}
