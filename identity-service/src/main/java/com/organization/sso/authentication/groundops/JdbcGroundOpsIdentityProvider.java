package com.organization.sso.authentication.groundops;

import com.organization.sso.config.SsoProperties;
import com.organization.sso.exceptions.BadRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;
import java.util.Optional;

public class JdbcGroundOpsIdentityProvider implements GroundOpsIdentityProvider {

    private static final Logger log = LoggerFactory.getLogger(JdbcGroundOpsIdentityProvider.class);
    private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();
    private static final PasswordEncoder ARGON2 = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    private final JdbcTemplate jdbcTemplate;
    private final String employeeTable;

    public JdbcGroundOpsIdentityProvider(
            @org.springframework.beans.factory.annotation.Qualifier("groundOpsJdbcTemplate")
            JdbcTemplate groundOpsJdbcTemplate,
            SsoProperties properties) {
        this.jdbcTemplate = groundOpsJdbcTemplate;
        this.employeeTable = validateTable(properties.getGroundops().getEmployeeTable());
    }

    @Override
    public Optional<GroundOpsIdentity> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        String sql = """
                SELECT TOP 1 _id, UserName, FirstName, LastName, MailId, Mobile,
                       RoleId, RoleName, GreytHR,
                       L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name,
                       L5Id, L5Name, TenantId, TenantName, IsActive,
                       CASE
                           WHEN Password IS NULL OR LTRIM(RTRIM(Password)) = '' THEN 'EMPTY'
                           WHEN Password LIKE '$2a$%' OR Password LIKE '$2b$%' OR Password LIKE '$2y$%' THEN 'BCRYPT'
                           WHEN Password LIKE '$argon2%' THEN 'ARGON2'
                           ELSE 'PLAINTEXT'
                       END AS PasswordFormat
                FROM __TABLE__
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(LTRIM(RTRIM(?)))
                ORDER BY CASE WHEN IsActive IN ('1','true','yes') THEN 0 ELSE 1 END, _id
                """.replace("__TABLE__", employeeTable);
        try {
            return jdbcTemplate.query(sql, rs -> {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new GroundOpsIdentity(
                        rs.getString("_id"),
                        rs.getString("UserName"),
                        rs.getString("FirstName"),
                        rs.getString("LastName"),
                        rs.getString("MailId"),
                        rs.getString("Mobile"),
                        rs.getString("RoleId"),
                        rs.getString("RoleName"),
                        rs.getString("GreytHR"),
                        rs.getString("L1Id"),
                        rs.getString("L1Name"),
                        rs.getString("L2Id"),
                        rs.getString("L2Name"),
                        rs.getString("L3Id"),
                        rs.getString("L3Name"),
                        rs.getString("L4Id"),
                        rs.getString("L4Name"),
                        rs.getString("L5Id"),
                        rs.getString("L5Name"),
                        rs.getString("TenantId"),
                        rs.getString("TenantName"),
                        isActive(rs.getString("IsActive")),
                        rs.getString("PasswordFormat")));
            }, username.trim());
        } catch (DataAccessException ex) {
            log.error("GroundOps employee lookup failed: {}", ex.getClass().getSimpleName());
            throw new GroundOpsUnavailableException("The GroundOps identity database is unavailable.", ex);
        }
    }

    @Override
    public boolean verifyPassword(String username, String rawPassword) {
        if (username == null || username.isBlank() || rawPassword == null || rawPassword.isEmpty()) {
            return false;
        }
        return findByUsername(username)
                .map(identity -> verify(identity, rawPassword))
                .orElse(false);
    }

    private boolean verify(GroundOpsIdentity identity, String rawPassword) {
        String format = identity.passwordFormat() == null ? "PLAINTEXT" : identity.passwordFormat();
        return switch (format) {
            case "EMPTY" -> false;
            case "BCRYPT" -> verifyHashed(identity.username(), rawPassword, "BCRYPT");
            case "ARGON2" -> verifyHashed(identity.username(), rawPassword, "ARGON2");
            default -> verifyPlaintext(identity.username(), rawPassword);
        };
    }

    private boolean verifyPlaintext(String username, String rawPassword) {
        String sql = """
                SELECT COUNT_BIG(1)
                FROM __TABLE__
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(LTRIM(RTRIM(?)))
                  AND Password = ?
                  AND Password IS NOT NULL
                  AND LTRIM(RTRIM(Password)) <> ''
                """.replace("__TABLE__", employeeTable);
        try {
            Long matches = jdbcTemplate.queryForObject(sql, Long.class, username.trim(), rawPassword);
            return matches != null && matches > 0;
        } catch (DataAccessException ex) {
            log.error("GroundOps password verification failed: {}", ex.getClass().getSimpleName());
            throw new GroundOpsUnavailableException("The GroundOps identity database is unavailable.", ex);
        }
    }

    private boolean verifyHashed(String username, String rawPassword, String format) {
        String sql = """
                SELECT Password
                FROM __TABLE__
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(LTRIM(RTRIM(?)))
                """.replace("__TABLE__", employeeTable);
        try {
            String hash = jdbcTemplate.query(sql, rs -> rs.next() ? rs.getString("Password") : null,
                    username.trim());
            if (hash == null || hash.isBlank()) {
                return false;
            }
            PasswordEncoder encoder = "BCRYPT".equals(format) ? BCRYPT : ARGON2;
            return encoder.matches(rawPassword, hash);
        } catch (DataAccessException ex) {
            log.error("GroundOps password verification failed: {}", ex.getClass().getSimpleName());
            throw new GroundOpsUnavailableException("The GroundOps identity database is unavailable.", ex);
        }
    }

    @Override
    public GroundOpsConnectivity verifyConnectivity() {
        try {
            String databaseName = jdbcTemplate.queryForObject("SELECT DB_NAME()", String.class);
            String loginName = jdbcTemplate.queryForObject("SELECT SUSER_SNAME()", String.class);
            String version = jdbcTemplate.queryForObject("SELECT CAST(SERVERPROPERTY('ProductVersion') AS nvarchar(100))",
                    String.class);
            Integer canRead = jdbcTemplate.queryForObject("""
                    SELECT CASE WHEN HAS_PERMS_BY_NAME(?, 'OBJECT', 'SELECT') = 1 THEN 1 ELSE 0 END
                    """, Integer.class, employeeTable.replace("[", "").replace("]", ""));
            Integer canWrite = jdbcTemplate.queryForObject("""
                    SELECT CASE WHEN HAS_PERMS_BY_NAME(?, 'OBJECT', 'UPDATE') = 1
                                     OR HAS_PERMS_BY_NAME(?, 'OBJECT', 'INSERT') = 1
                                     OR HAS_PERMS_BY_NAME(?, 'OBJECT', 'DELETE') = 1
                                THEN 1 ELSE 0 END
                    """, Integer.class,
                    employeeTable.replace("[", "").replace("]", ""),
                    employeeTable.replace("[", "").replace("]", ""),
                    employeeTable.replace("[", "").replace("]", ""));
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT_BIG(1) FROM " + employeeTable, Long.class);
            return new GroundOpsConnectivity(true, databaseName, loginName, version,
                    count == null ? 0 : count, canRead != null && canRead == 1,
                    canWrite != null && canWrite == 1, "GroundOps read-only identity source is reachable.");
        } catch (DataAccessException ex) {
            log.error("GroundOps connectivity check failed: {}", ex.getClass().getSimpleName());
            return new GroundOpsConnectivity(false, null, null, null, 0, false, false,
                    "GroundOps connectivity failed: " + ex.getClass().getSimpleName());
        }
    }

    public static boolean isActive(String value) {
        if (value == null) {
            return false;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return normalized.equals("1") || normalized.equals("true") || normalized.equals("yes");
    }

    private static String validateTable(String configured) {
        String table = configured == null || configured.isBlank()
                ? "dbo.UserDetails" : configured.trim();
        if (!table.matches("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?$")) {
            throw new BadRequestException("Invalid GroundOps employee table configuration.");
        }
        String[] parts = table.split("\\.");
        if (parts.length == 1) {
            return "[" + parts[0] + "]";
        }
        return "[" + parts[0] + "]." + "[" + parts[1] + "]";
    }

    public static class GroundOpsUnavailableException extends RuntimeException {
        public GroundOpsUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
