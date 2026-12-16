package com.attendance.management.service;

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
import java.util.Locale;

/** Authenticates active administrator accounts against dbo.UserDetails in Azure SQL. */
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
        return authenticate(request, true);
    }

    @Transactional(readOnly = true)
    public LoginUserDto loginMobile(LoginRequest request) {
        return authenticate(request, false);
    }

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

    private LoginUserDto authenticate(LoginRequest request, boolean requireAdministrator) {
        if (jwtService.isEnforcementEnabled()) {
            jwtService.ensureConfigured();
        }
        if (request == null
                || isBlank(request.username())
                || request.password() == null
                || request.password().isEmpty()) {
            throw new InvalidCredentialsException();
        }

        Account account = jdbc.query("""
                SELECT TOP 1 _id, UserName, FirstName, LastName, RoleName, IsActive, Password
                FROM dbo.UserDetails
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                """, rs -> rs.next()
                ? new Account(
                        rs.getString("_id"),
                        rs.getString("UserName"),
                        rs.getString("FirstName"),
                        rs.getString("LastName"),
                        rs.getString("RoleName"),
                        rs.getString("IsActive"),
                        rs.getString("Password"))
                : null,
                request.username().trim());

        if (account == null
                || !isActive(account.active())
                || (requireAdministrator && !isAdministrator(account.role()))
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
                expiresAt);
    }

    private static boolean passwordMatches(String supplied, String stored) {
        if (stored == null) {
            return false;
        }
        return MessageDigest.isEqual(
                supplied.getBytes(StandardCharsets.UTF_8),
                stored.getBytes(StandardCharsets.UTF_8));
    }

    private static boolean isAdministrator(String role) {
        if (role == null) {
            return false;
        }
        String normalized = role.trim().toLowerCase(Locale.ROOT);
        return normalized.equals("admin") || normalized.equals("administrator");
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
            String password) {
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
