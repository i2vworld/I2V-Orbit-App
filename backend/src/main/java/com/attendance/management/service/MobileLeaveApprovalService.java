package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileLeaveApprovalDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.exception.ResourceNotFoundException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mobile leave approval queue (FT0006) over dbo.Leaves.
 *
 * <p>Queue rows are other employees' leave requests in the approver's tenant
 * with status 0/1/2. Legacy rows sometimes have a NULL or blank TenantId; those
 * rows are treated as belonging to the approver's tenant (single-tenant legacy
 * data) alongside rows whose TenantId matches exactly. Approving advances one
 * stage (0 Supervisor -> 1, 1 OM -> 2, 2 Finance -> 3); rejecting sets 4 and
 * appends the same JSON entry shape already stored in LeaveApprovedHistory.</p>
 */
@Service
public class MobileLeaveApprovalService {

    static final String FEATURE_ID = "FT0006";
    static final int MAX_REMARKS = 500;
    private static final Pattern LEGACY_DATE = Pattern.compile("^(\\d{2})-(\\d{2})-(\\d{4})$");
    private static final Pattern ISO_DATE_PREFIX = Pattern.compile("^(\\d{4}-\\d{2}-\\d{2}).*");
    private static final DateTimeFormatter API_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final JdbcTemplate jdbc;
    private final MobileAccessSupport access;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public MobileLeaveApprovalService(JdbcTemplate jdbc, RbacService rbacService) {
        this.jdbc = jdbc;
        this.access = new MobileAccessSupport(jdbc, rbacService);
    }

    @Transactional(readOnly = true)
    public MobileLeaveApprovalDto.ApprovalPage approvals(String username) {
        EffectivePermissionsDto permissions = access.requireFeature(username, FEATURE_ID, false);
        MobileAccessSupport.Actor actor = access.loadActor(username);
        String tenantId = MobileAccessSupport.resolveTenantId(permissions, actor);
        List<MobileLeaveApprovalDto.ApprovalRow> rows = jdbc.query("""
                SELECT TOP 100 _id, UserName, UserFirstName, RoleName, FromDate, ToDate,
                       LeavePurpose, LeaveStatus, Remarks, CreatedDate
                FROM dbo.Leaves
                WHERE (TenantId = ? OR TenantId IS NULL OR LTRIM(RTRIM(TenantId)) = '')
                  AND LOWER(LTRIM(RTRIM(COALESCE(UserName, '')))) <> LOWER(?)
                  AND LTRIM(RTRIM(COALESCE(LeaveStatus, ''))) IN ('0', '1', '2')
                ORDER BY CreatedDate DESC, _id DESC
                """, (rs, rowNum) -> toRow(rs), tenantId, actor.username());
        return new MobileLeaveApprovalDto.ApprovalPage(rows);
    }

    @Transactional
    public MobileWorkspaceDto.MutationResult approve(String username, String leaveId, String remarks) {
        return review(username, leaveId, remarks, true);
    }

    @Transactional
    public MobileWorkspaceDto.MutationResult reject(String username, String leaveId, String remarks) {
        return review(username, leaveId, remarks, false);
    }

    private MobileWorkspaceDto.MutationResult review(
            String username, String leaveId, String remarks, boolean approve) {
        EffectivePermissionsDto permissions = access.requireFeature(username, FEATURE_ID, true);
        MobileAccessSupport.Actor actor = access.loadActor(username);
        String tenantId = MobileAccessSupport.resolveTenantId(permissions, actor);
        String remarksText = MobileAccessSupport.trimToEmpty(remarks);
        if (remarksText.length() > MAX_REMARKS) {
            throw new InvalidFilterException("Remarks cannot exceed 500 characters.");
        }

        List<LeaveRecord> rows = jdbc.query("""
                SELECT _id, UserName, LeaveStatus, TenantId, LeaveApprovedHistory
                FROM dbo.Leaves
                WHERE _id = ?
                """, (rs, rowNum) -> new LeaveRecord(
                MobileAccessSupport.text(rs.getString("_id")),
                MobileAccessSupport.text(rs.getString("UserName")),
                MobileAccessSupport.trimToEmpty(rs.getString("LeaveStatus")),
                MobileAccessSupport.text(rs.getString("TenantId")),
                MobileAccessSupport.text(rs.getString("LeaveApprovedHistory"))),
                MobileAccessSupport.trimToEmpty(leaveId));
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Leave request not found.");
        }
        LeaveRecord row = rows.get(0);
        if (!tenantMatches(row.tenantId(), tenantId)) {
            throw new ResourceNotFoundException("Leave request not found.");
        }
        if (MobileAccessSupport.sameUser(actor.username(), row.userName())) {
            throw new ForbiddenException("You cannot review your own leave request.");
        }
        String status = row.status();
        if (!"0".equals(status) && !"1".equals(status) && !"2".equals(status)) {
            throw new InvalidFilterException("Only pending leave requests can be reviewed.");
        }

        int nextStatus = approve ? Integer.parseInt(status) + 1 : 4;
        String nextStatusText = String.valueOf(nextStatus);
        String now = MobileAccessSupport.now();
        String approvedByName = MobileAccessSupport.displayName(actor);
        String history = appendHistory(
                row.history(), nextStatus, actor.username(), approvedByName, now, remarksText);
        jdbc.update("""
                UPDATE dbo.Leaves
                SET LeaveStatus = ?, ApprovedBy = ?, ApprovedFirstName = ?, ApprovedDate = ?,
                    ApprovalRemarks = ?, LeaveApprovedHistory = ?, UpdatedBy = ?, UpdatedDate = ?
                WHERE _id = ?
                """,
                nextStatusText, actor.username(), approvedByName, now,
                remarksText, history, actor.username(), now, row.id());
        return new MobileWorkspaceDto.MutationResult(
                row.id(),
                approve ? "Leave approved successfully." : "Leave rejected successfully.");
    }

    private String appendHistory(
            String existing,
            int statusCode,
            String approvedBy,
            String approvedByName,
            String approvedDate,
            String remarks) {
        ArrayNode array = objectMapper.createArrayNode();
        if (existing != null && !existing.isBlank()) {
            try {
                JsonNode root = objectMapper.readTree(existing);
                if (root != null && root.isArray()) {
                    for (JsonNode node : root) {
                        if (node != null && node.isObject()) {
                            array.add(node);
                        }
                    }
                }
            } catch (Exception ignored) {
                // Invalid history is replaced with a fresh array.
            }
        }
        ObjectNode entry = objectMapper.createObjectNode();
        entry.put("LeaveStatus", statusCode);
        entry.put("ApprovedBy", approvedBy);
        entry.put("ApprovedFirstName", approvedByName);
        entry.put("ApprovedDate", approvedDate);
        entry.put("ApprovalRemarks", remarks);
        array.add(entry);
        try {
            return objectMapper.writeValueAsString(array);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Leave approval history could not be encoded.", ex);
        }
    }

    private static boolean tenantMatches(String rowTenantId, String callerTenantId) {
        String rowTenant = MobileAccessSupport.trimToEmpty(rowTenantId);
        return rowTenant.isEmpty() || rowTenant.equalsIgnoreCase(callerTenantId);
    }

    static String statusLabel(String status) {
        return switch (MobileAccessSupport.trimToEmpty(status)) {
            case "0" -> "Pending";
            case "1" -> "Supervisor approved";
            case "2" -> "OM approved";
            case "3" -> "Finance approved";
            case "4" -> "Rejected";
            default -> {
                String normalized = MobileAccessSupport.trimToEmpty(status);
                yield normalized.isEmpty() ? "Unknown" : normalized;
            }
        };
    }

    private static MobileLeaveApprovalDto.ApprovalRow toRow(ResultSet rs) throws SQLException {
        String status = MobileAccessSupport.trimToEmpty(rs.getString("LeaveStatus"));
        return new MobileLeaveApprovalDto.ApprovalRow(
                MobileAccessSupport.text(rs.getString("_id")),
                MobileAccessSupport.text(rs.getString("UserName")),
                MobileAccessSupport.text(rs.getString("UserFirstName")),
                MobileAccessSupport.text(rs.getString("RoleName")),
                normalizeDate(rs.getString("FromDate")),
                normalizeDate(rs.getString("ToDate")),
                MobileAccessSupport.text(rs.getString("LeavePurpose")),
                status,
                statusLabel(status),
                MobileAccessSupport.text(rs.getString("Remarks")),
                MobileAccessSupport.text(rs.getString("CreatedDate")));
    }

    /** Normalises legacy dd-MM-yyyy leave dates to yyyy-MM-dd; ISO values are kept as dates. */
    private static String normalizeDate(String value) {
        String raw = MobileAccessSupport.text(value);
        if (raw == null) {
            return null;
        }
        Matcher legacy = LEGACY_DATE.matcher(raw);
        if (legacy.matches()) {
            try {
                return LocalDate.of(
                        Integer.parseInt(legacy.group(3)),
                        Integer.parseInt(legacy.group(2)),
                        Integer.parseInt(legacy.group(1))).format(API_DATE);
            } catch (RuntimeException ignored) {
                return raw;
            }
        }
        Matcher iso = ISO_DATE_PREFIX.matcher(raw);
        if (iso.matches()) {
            try {
                return LocalDate.parse(iso.group(1), API_DATE).format(API_DATE);
            } catch (DateTimeParseException ignored) {
                return raw;
            }
        }
        return raw;
    }

    private record LeaveRecord(
            String id,
            String userName,
            String status,
            String tenantId,
            String history) {
    }
}
