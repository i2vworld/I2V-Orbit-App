package com.attendance.management.service;

import com.attendance.management.dto.CurrentEmployeeDto;
import com.attendance.management.dto.LoginRequest;
import com.attendance.management.dto.LoginUserDto;
import com.attendance.management.dto.UserProfileDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.JwtService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Authenticates active employee accounts against dbo.UserDetails in Azure SQL. */
@Service
public class AuthenticationService {

    private final JdbcTemplate jdbc;
    private final JwtService jwtService;

    public AuthenticationService(JdbcTemplate jdbc, JwtService jwtService) {
        this.jdbc = jdbc;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public LoginUserDto login(LoginRequest request) {
        if (jwtService.isEnforcementEnabled()) {
            jwtService.ensureConfigured();
        }
        if (request == null
                || isBlank(request.username())
                || request.password() == null
                || request.password().isEmpty()) {
            throw new InvalidCredentialsException();
        }

        Account account = findAccount(request.username());
        if (account == null
                || !isActive(account.active())
                || !passwordMatches(request.password(), account.password())) {
            throw new InvalidCredentialsException();
        }

        String displayName = displayName(account.firstName(), account.lastName(), account.username());
        long expiresAt = jwtService.isConfigured() ? jwtService.expiresAtEpochMillis() : 0;
        String accessToken = jwtService.isConfigured()
                ? jwtService.issueToken(
                        account.id(), clean(account.username()), clean(account.role()), expiresAt)
                : "";

        return new LoginUserDto(
                account.id(),
                clean(account.username()),
                displayName,
                clean(account.role()),
                accessToken,
                "Bearer",
                expiresAt,
                EmployeeAvatarService.AVATAR_ENDPOINT);
    }

    /** Sign-in used by the I2V Orbit mobile app (any active employee). */
    @Transactional(readOnly = true)
    public LoginUserDto loginMobile(LoginRequest request) {
        return login(request);
    }

    @Transactional(readOnly = true)
    public CurrentEmployeeDto currentEmployee(String username) {
        Account account = findAccount(username);
        if (account == null) {
            return null;
        }
        return new CurrentEmployeeDto(
                clean(account.id()),
                clean(account.username()),
                displayName(account.firstName(), account.lastName(), account.username()),
                clean(account.role()),
                EmployeeAvatarService.AVATAR_ENDPOINT);
    }

    /** Detailed profile with role/tenant metadata (used by the mobile profile refresh). */
    @Transactional(readOnly = true)
    public UserProfileDto profile(String username) {
        String normalized = clean(username);
        if (normalized.isEmpty()) {
            throw new InvalidCredentialsException();
        }

        ProfileAccount account = jdbc.query("""
                SELECT TOP 1 _id, UserName, FirstName, LastName, RoleName, RoleId,
                             TenantId, TenantName, IsActive, IsSuperUser
                FROM dbo.UserDetails
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                """, rs -> rs.next()
                ? new ProfileAccount(
                        rs.getString("_id"),
                        rs.getString("UserName"),
                        rs.getString("FirstName"),
                        rs.getString("LastName"),
                        rs.getString("RoleName"),
                        rs.getString("RoleId"),
                        rs.getString("TenantId"),
                        rs.getString("TenantName"),
                        rs.getString("IsActive"),
                        rs.getString("IsSuperUser"))
                : null,
                normalized);

        if (account == null || !isActive(account.active())) {
            throw new InvalidCredentialsException();
        }

        return new UserProfileDto(
                account.id(),
                clean(account.username()),
                displayName(account.firstName(), account.lastName(), account.username()),
                clean(account.role()),
                clean(account.roleId()),
                clean(account.tenantId()),
                clean(account.tenantName()),
                true,
                isActive(account.superUser()));
    }

    private Account findAccount(String username) {
        if (isBlank(username)) {
            return null;
        }
        return jdbc.query("""
                SELECT TOP 1 _id, UserName, FirstName, LastName, RoleName, IsActive, Password, UserDP
                FROM dbo.UserDetails
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(LTRIM(RTRIM(?)))
                ORDER BY CASE WHEN LOWER(LTRIM(RTRIM(IsActive))) IN ('1', 'true', 'yes') THEN 0 ELSE 1 END, _id
                """, rs -> rs.next()
                ? new Account(
                        rs.getString("_id"),
                        rs.getString("UserName"),
                        rs.getString("FirstName"),
                        rs.getString("LastName"),
                        rs.getString("RoleName"),
                        rs.getString("IsActive"),
                        rs.getString("Password"),
                        rs.getString("UserDP"))
                : null,
                username.trim());
    }

    private static boolean passwordMatches(String supplied, String stored) {
        if (stored == null) {
            return false;
        }
        return MessageDigest.isEqual(
                supplied.getBytes(StandardCharsets.UTF_8),
                stored.getBytes(StandardCharsets.UTF_8));
    }

    private static boolean isActive(String value) {
        if (value == null) {
            return false;
        }
        String normalized = value.trim();
        return normalized.equals("1")
                || normalized.equalsIgnoreCase("true")
                || normalized.equalsIgnoreCase("yes");
    }

    private static String displayName(String first, String last, String username) {
        String name = ((first == null ? "" : first.trim()) + " "
                + (last == null ? "" : last.trim())).trim();
        return name.isEmpty() ? clean(username) : name;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record Account(
            String id,
            String username,
            String firstName,
            String lastName,
            String role,
            String active,
            String password,
            String avatarUrl) {
    }

    private record ProfileAccount(
            String id,
            String username,
            String firstName,
            String lastName,
            String role,
            String roleId,
            String tenantId,
            String tenantName,
            String active,
            String superUser) {
    }
}
