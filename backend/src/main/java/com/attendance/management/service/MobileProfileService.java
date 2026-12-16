package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileChangePasswordRequest;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidFilterException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

/** Authenticated mobile profile actions. */
@Service
public class MobileProfileService {

    private static final String CHANGE_PASSWORD_FEATURE_ID = "FT0039";
    private static final DateTimeFormatter NOW_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");

    private final JdbcTemplate jdbc;
    private final RbacService rbacService;

    public MobileProfileService(JdbcTemplate jdbc, RbacService rbacService) {
        this.jdbc = jdbc;
        this.rbacService = rbacService;
    }

    @Transactional
    public void changePassword(String username, MobileChangePasswordRequest request) {
        requireFeature(username, CHANGE_PASSWORD_FEATURE_ID);
        if (request == null
                || request.currentPassword() == null
                || request.newPassword() == null) {
            throw new InvalidFilterException("Current and new passwords are required.");
        }
        String current = request.currentPassword();
        String next = request.newPassword();
        if (next.length() < 6 || next.length() > 200) {
            throw new InvalidFilterException(
                    "New password must be between 6 and 200 characters.");
        }
        if (current.equals(next)) {
            throw new InvalidFilterException(
                    "New password must be different from the current password.");
        }

        String stored = jdbc.query("""
                SELECT TOP 1 Password
                FROM dbo.UserDetails
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                """, rs -> rs.next() ? rs.getString("Password") : null, username);
        if (stored == null
                || !MessageDigest.isEqual(
                        current.getBytes(StandardCharsets.UTF_8),
                        stored.getBytes(StandardCharsets.UTF_8))) {
            throw new InvalidFilterException("Current password is incorrect.");
        }

        int updated = jdbc.update("""
                UPDATE dbo.UserDetails
                SET Password = ?, UpdatedBy = ?, UpdatedDate = ?
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                """, next, username, OffsetDateTime.now().format(NOW_FORMAT), username);
        if (updated == 0) {
            throw new InvalidFilterException("User not found.");
        }
    }

    private void requireFeature(String username, String featureId) {
        EffectivePermissionsDto permissions = rbacService.effectivePermissions(username);
        boolean allowed = permissions.permissions() != null
                && permissions.permissions().stream()
                        .filter(feature -> feature.granted())
                        .anyMatch(feature -> featureId.equalsIgnoreCase(feature.featureId()));
        if (!allowed) {
            throw new ForbiddenException(
                    "The requested account action is not enabled for this account.");
        }
    }
}
