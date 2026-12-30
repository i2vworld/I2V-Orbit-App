package com.attendance.management.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The server-side data scope for the current workspace request.
 *
 * <p>The caller's identity and role are resolved from the validated token and
 * the employee directory. The visible employee set is computed from explicit
 * reporting relationships; an employee may have more than one supervisor.
 * A fail-closed territory fallback is applied only to active Field Officers
 * without an explicit manager: they attach to the single active Supervisor in
 * the same L4 territory. Ambiguous or missing territory cases remain
 * self-only.</p>
 */
public record WorkspaceAccess(
        String username,
        WorkspaceRole role,
        boolean allEmployees,
        Set<String> visibleUserNames,
        String supervisorId,
        String operationsManagerId,
        boolean allAttendance
) {

    public WorkspaceAccess(String username,
                           WorkspaceRole role,
                           boolean allEmployees,
                           Set<String> visibleUserNames,
                           String supervisorId,
                           String operationsManagerId) {
        this(username, role, allEmployees, visibleUserNames, supervisorId, operationsManagerId, false);
    }

    public WorkspaceAccess {
        visibleUserNames = visibleUserNames == null
                ? Set.of()
                : Set.copyOf(new LinkedHashSet<>(visibleUserNames));
    }

    public static WorkspaceAccess admin(String username) {
        return new WorkspaceAccess(
                normalize(username), WorkspaceRole.ADMIN, true, Set.of(), null, null, false);
    }

    public static WorkspaceAccess employee(String username) {
        String normalized = normalize(username);
        return new WorkspaceAccess(
                normalized, WorkspaceRole.EMPLOYEE, false,
                normalized == null ? Set.of() : Set.of(normalized), null, null, false);
    }

    /** True when the role has the FIELDFORCE feature and can read all attendance reports. */
    public boolean canViewAllAttendance() {
        return allEmployees || allAttendance;
    }

    public boolean canView(String employeeUserName) {
        if (allEmployees) {
            return true;
        }
        String normalized = normalize(employeeUserName);
        return normalized != null && visibleUserNames.contains(normalized);
    }

    public boolean isAdmin() {
        return role == WorkspaceRole.ADMIN;
    }

    /**
     * Stable cache namespace. Admin scopes share the global cache, while every
     * other scope gets a short fingerprint of its visible employee set.
     */
    public String cacheKey() {
        if (allEmployees) {
            return "rbac-all";
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(String.valueOf(role).getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update((byte) (allAttendance ? 1 : 0));
            for (String value : visibleUserNames.stream().sorted().toList()) {
                digest.update(value.getBytes(StandardCharsets.UTF_8));
                digest.update((byte) 0);
            }
            return "rbac-" + HexFormat.of().formatHex(digest.digest(), 0, 12);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available.", e);
        }
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim().toLowerCase();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
