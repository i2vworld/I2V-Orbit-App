package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidCredentialsException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Shared helpers for the mobile feature services: RBAC feature gating, actor
 * loading and the ID/timestamp formats used by {@link MobileWorkspaceService}.
 *
 * <p>Mirrors the private {@code requireFeature}/{@code loadActor} helpers in
 * MobileWorkspaceService and MobileExpenseService without changing them.
 * Timestamps are written in UTC with the legacy {@code +0000} suffix.</p>
 */
final class MobileAccessSupport {

    static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    static final DateTimeFormatter API_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    static final DateTimeFormatter NOW = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");

    private final JdbcTemplate jdbc;
    private final RbacService rbacService;

    MobileAccessSupport(JdbcTemplate jdbc, RbacService rbacService) {
        this.jdbc = jdbc;
        this.rbacService = rbacService;
    }

    EffectivePermissionsDto requireFeature(String username, String featureId, boolean write) {
        String normalized = trimToEmpty(username);
        if (normalized.isEmpty()) {
            throw new InvalidCredentialsException();
        }
        EffectivePermissionsDto permissions = rbacService.effectivePermissions(normalized);
        if (!permissions.active()) {
            throw new InvalidCredentialsException();
        }
        RbacFeatureDto grant = permissions.permissions() == null ? null
                : permissions.permissions().stream()
                        .filter(feature -> feature.granted()
                                && featureId.equalsIgnoreCase(feature.featureId()))
                        .findFirst()
                        .orElse(null);
        if (grant == null) {
            throw new ForbiddenException("The required feature is not enabled for this account.");
        }
        if (write && grant.readOnly()) {
            throw new ForbiddenException("This feature is read-only for this account.");
        }
        return permissions;
    }

    Actor loadActor(String username) {
        List<Actor> rows = jdbc.query("""
                SELECT UserName, FirstName, LastName, RoleId, RoleName, TenantId, TenantName,
                       L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name,
                       SupervisorId
                FROM dbo.UserDetails
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                """, (rs, rowNum) -> new Actor(
                text(rs.getString("UserName")),
                text(rs.getString("FirstName")),
                text(rs.getString("LastName")),
                text(rs.getString("RoleId")),
                text(rs.getString("RoleName")),
                text(rs.getString("TenantId")),
                text(rs.getString("TenantName")),
                text(rs.getString("L1Id")), text(rs.getString("L1Name")),
                text(rs.getString("L2Id")), text(rs.getString("L2Name")),
                text(rs.getString("L3Id")), text(rs.getString("L3Name")),
                text(rs.getString("L4Id")), text(rs.getString("L4Name")),
                text(rs.getString("L5Id")), text(rs.getString("L5Name")),
                text(rs.getString("SupervisorId"))), username);
        if (rows.isEmpty()) {
            throw new InvalidCredentialsException();
        }
        return rows.get(0);
    }

    static String resolveTenantId(EffectivePermissionsDto permissions, Actor actor) {
        String tenantId = firstNonBlank(
                permissions == null ? null : text(permissions.tenantId()), actor.tenantId());
        if (tenantId == null) {
            throw new ForbiddenException("The account has no tenant scope.");
        }
        return tenantId;
    }

    static String resolveTenantName(
            EffectivePermissionsDto permissions, Actor actor, String tenantId) {
        return defaultIfBlank(firstNonBlank(
                permissions == null ? null : text(permissions.tenantName()),
                actor.tenantName()), tenantId);
    }

    static String displayName(Actor actor) {
        String combined = (trimToEmpty(actor.firstName()) + " " + trimToEmpty(actor.lastName())).trim();
        return combined.isEmpty() ? trimToEmpty(actor.username()) : combined;
    }

    static boolean sameUser(String left, String right) {
        String a = trimToEmpty(left);
        String b = trimToEmpty(right);
        return !a.isEmpty() && !b.isEmpty() && a.equalsIgnoreCase(b);
    }

    static String newId() {
        return String.valueOf(System.currentTimeMillis())
                + String.format("%05d", ThreadLocalRandom.current().nextInt(0, 100000));
    }

    static String now() {
        return OffsetDateTime.now(ZoneOffset.UTC).format(NOW);
    }

    static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    static String text(String value) {
        String trimmed = trimToEmpty(value);
        return trimmed.isEmpty() ? null : trimmed;
    }

    static String defaultIfBlank(String value, String fallback) {
        String normalized = trimToEmpty(value);
        return normalized.isEmpty() ? fallback : normalized;
    }

    static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            String normalized = text(value);
            if (normalized != null) {
                return normalized;
            }
        }
        return null;
    }

    record Actor(
            String username,
            String firstName,
            String lastName,
            String roleId,
            String roleName,
            String tenantId,
            String tenantName,
            String l1Id,
            String l1Name,
            String l2Id,
            String l2Name,
            String l3Id,
            String l3Name,
            String l4Id,
            String l4Name,
            String l5Id,
            String l5Name,
            String supervisorId) {
    }
}
