package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileGrievanceDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.exception.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Mobile grievance workspace (FT0100): current-user list/detail and submit.
 *
 * <p>Rows live in {@code dbo.Grievance} (created by
 * V7__grievance_feature.sql) and are always scoped to the authenticated user
 * and the caller's RBAC tenant. Status codes: 0 Open, 1 In Review, 2 Resolved,
 * 3 Closed.</p>
 */
@Service
public class MobileGrievanceService {

    static final String FEATURE_ID = "FT0100";
    static final int MAX_CATEGORY = 100;
    static final int MAX_SUBJECT = 200;
    static final int MAX_DESCRIPTION = 4000;
    private static final Set<String> PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH");
    private static final String COLUMNS = """
            _id, UserName, CreatedBy, Category, Subject, Description, Priority, Status,
            ResolutionRemarks, CreatedDate, UpdatedDate, TenantId
            """;

    private final JdbcTemplate jdbc;
    private final MobileAccessSupport access;

    public MobileGrievanceService(JdbcTemplate jdbc, RbacService rbacService) {
        this.jdbc = jdbc;
        this.access = new MobileAccessSupport(jdbc, rbacService);
    }

    @Transactional(readOnly = true)
    public MobileGrievanceDto.GrievancePage grievances(String username, String status) {
        EffectivePermissionsDto permissions = access.requireFeature(username, FEATURE_ID, false);
        MobileAccessSupport.Actor actor = access.loadActor(username);
        String tenantId = MobileAccessSupport.resolveTenantId(permissions, actor);
        String statusFilter = MobileAccessSupport.trimToEmpty(status);
        if (!statusFilter.isEmpty() && !isKnownStatus(statusFilter)) {
            throw new InvalidFilterException("Status must be one of 0, 1, 2 or 3.");
        }
        List<MobileGrievanceDto.GrievanceRow> rows = jdbc.query("""
                SELECT TOP 100 %s
                FROM dbo.Grievance
                WHERE (LOWER(LTRIM(RTRIM(COALESCE(UserName, '')))) = LOWER(?)
                       OR LOWER(LTRIM(RTRIM(COALESCE(CreatedBy, '')))) = LOWER(?))
                  AND TenantId = ?
                  AND (? = '' OR LTRIM(RTRIM(COALESCE(Status, ''))) = ?)
                ORDER BY CreatedDate DESC, _id DESC
                """.formatted(COLUMNS), (rs, rowNum) -> toDto(rs),
                actor.username(), actor.username(), tenantId, statusFilter, statusFilter);
        return new MobileGrievanceDto.GrievancePage(rows);
    }

    @Transactional
    public MobileWorkspaceDto.MutationResult create(
            String username, MobileGrievanceDto.GrievanceCreateRequest request) {
        if (request == null) {
            throw new InvalidFilterException("Grievance details are required.");
        }
        EffectivePermissionsDto permissions = access.requireFeature(username, FEATURE_ID, true);
        MobileAccessSupport.Actor actor = access.loadActor(username);
        String tenantId = MobileAccessSupport.resolveTenantId(permissions, actor);
        String tenantName = MobileAccessSupport.resolveTenantName(permissions, actor, tenantId);

        String category = required(request.category(), "Category is required.");
        if (category.length() > MAX_CATEGORY) {
            throw new InvalidFilterException("Category cannot exceed 100 characters.");
        }
        String subject = required(request.subject(), "Subject is required.");
        if (subject.length() > MAX_SUBJECT) {
            throw new InvalidFilterException("Subject cannot exceed 200 characters.");
        }
        String description = required(request.description(), "Description is required.");
        if (description.length() > MAX_DESCRIPTION) {
            throw new InvalidFilterException("Description cannot exceed 4000 characters.");
        }
        String priority = MobileAccessSupport.trimToEmpty(request.priority()).toUpperCase(Locale.ROOT);
        if (priority.isEmpty()) {
            priority = "MEDIUM";
        }
        if (!PRIORITIES.contains(priority)) {
            throw new InvalidFilterException("Priority must be LOW, MEDIUM or HIGH.");
        }

        String id = MobileAccessSupport.newId();
        String localId = UUID.randomUUID().toString();
        String now = MobileAccessSupport.now();
        String employeeName = MobileAccessSupport.displayName(actor);
        jdbc.update("""
                INSERT INTO dbo.Grievance
                (_id, GrievanceLocalId, UserName, EmployeeName, Category, Subject, Description,
                 Priority, Status, ResolutionRemarks, SupervisorUserName, CreatedBy, CreatedDate,
                 UpdatedBy, UpdatedDate, TenantId, TenantName,
                 L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, '0', NULL, ?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id, localId, actor.username(), employeeName, category, subject, description,
                priority, actor.supervisorId(), actor.username(), now, actor.username(), now,
                tenantId, tenantName,
                actor.l1Id(), actor.l1Name(), actor.l2Id(), actor.l2Name(),
                actor.l3Id(), actor.l3Name(), actor.l4Id(), actor.l4Name(),
                actor.l5Id(), actor.l5Name());
        return new MobileWorkspaceDto.MutationResult(id, "Grievance submitted successfully.");
    }

    @Transactional(readOnly = true)
    public MobileGrievanceDto.GrievanceRow grievance(String username, String id) {
        EffectivePermissionsDto permissions = access.requireFeature(username, FEATURE_ID, false);
        MobileAccessSupport.Actor actor = access.loadActor(username);
        String tenantId = MobileAccessSupport.resolveTenantId(permissions, actor);
        List<GrievanceRecord> rows = jdbc.query(
                "SELECT " + COLUMNS + " FROM dbo.Grievance WHERE _id = ?",
                (rs, rowNum) -> toRecord(rs), MobileAccessSupport.trimToEmpty(id));
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Grievance not found.");
        }
        GrievanceRecord row = rows.get(0);
        if (!tenantId.equalsIgnoreCase(MobileAccessSupport.trimToEmpty(row.tenantId()))) {
            throw new ResourceNotFoundException("Grievance not found.");
        }
        if (!MobileAccessSupport.sameUser(actor.username(), row.userName())
                && !MobileAccessSupport.sameUser(actor.username(), row.createdBy())) {
            throw new ForbiddenException("You do not have access to this grievance.");
        }
        return row.toDto();
    }

    static String statusLabel(String status) {
        String normalized = MobileAccessSupport.trimToEmpty(status);
        return switch (normalized) {
            case "0" -> "Open";
            case "1" -> "In Review";
            case "2" -> "Resolved";
            case "3" -> "Closed";
            default -> normalized.isEmpty() ? "Unknown" : normalized;
        };
    }

    private static boolean isKnownStatus(String status) {
        return "0".equals(status) || "1".equals(status)
                || "2".equals(status) || "3".equals(status);
    }

    private static String required(String value, String message) {
        String normalized = MobileAccessSupport.trimToEmpty(value);
        if (normalized.isEmpty()) {
            throw new InvalidFilterException(message);
        }
        return normalized;
    }

    private static GrievanceRecord toRecord(ResultSet rs) throws SQLException {
        return new GrievanceRecord(
                MobileAccessSupport.text(rs.getString("_id")),
                MobileAccessSupport.text(rs.getString("UserName")),
                MobileAccessSupport.text(rs.getString("CreatedBy")),
                MobileAccessSupport.text(rs.getString("Category")),
                MobileAccessSupport.text(rs.getString("Subject")),
                MobileAccessSupport.text(rs.getString("Description")),
                MobileAccessSupport.text(rs.getString("Priority")),
                MobileAccessSupport.trimToEmpty(rs.getString("Status")),
                MobileAccessSupport.text(rs.getString("ResolutionRemarks")),
                MobileAccessSupport.text(rs.getString("CreatedDate")),
                MobileAccessSupport.text(rs.getString("UpdatedDate")),
                MobileAccessSupport.text(rs.getString("TenantId")));
    }

    private static MobileGrievanceDto.GrievanceRow toDto(ResultSet rs) throws SQLException {
        return toRecord(rs).toDto();
    }

    private record GrievanceRecord(
            String id,
            String userName,
            String createdBy,
            String category,
            String subject,
            String description,
            String priority,
            String status,
            String resolutionRemarks,
            String createdAt,
            String updatedAt,
            String tenantId) {

        private MobileGrievanceDto.GrievanceRow toDto() {
            return new MobileGrievanceDto.GrievanceRow(
                    id, category, subject, description, priority, status,
                    statusLabel(status), resolutionRemarks, createdAt, updatedAt);
        }
    }
}
