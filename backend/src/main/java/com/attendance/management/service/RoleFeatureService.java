package com.attendance.management.service;

import com.attendance.management.dto.AdminRoleFeatureDtos.Catalog;
import com.attendance.management.dto.AdminRoleFeatureDtos.FeatureModule;
import com.attendance.management.dto.AdminRoleFeatureDtos.FeatureOption;
import com.attendance.management.dto.AdminRoleFeatureDtos.RoleOption;
import com.attendance.management.dto.AdminRoleFeatureDtos.RoleState;
import com.attendance.management.dto.AdminRoleFeatureDtos.SaveRequest;
import com.attendance.management.exception.InvalidFilterException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Reads and writes the legacy dbo.RoleFeatureMapping table shared with the
 * GroundOps web application. Role permissions are identified by the role's
 * business RoleId (for example RL000027) and each FeatureId (for example
 * FT0012).
 */
@Service
public class RoleFeatureService {

    private static final DateTimeFormatter ISO_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");
    private static final String EMPTY_LEGACY_DATE = "0001-01-01T00:00:00.000+0000";

    private final JdbcTemplate jdbc;

    public RoleFeatureService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Catalog catalog() {
        List<RoleOption> roles = activeRoles();
        List<FeatureModule> modules = activeModules();
        return new Catalog(roles, modules);
    }

    @Transactional(readOnly = true)
    public RoleState roleState(String roleId) {
        RoleRow role = findRole(roleId);
        if (role == null) {
            throw new InvalidFilterException("Role not found.");
        }
        List<String> activeIds = jdbc.queryForList("""
                SELECT DISTINCT FeatureId
                FROM dbo.RoleFeatureMapping
                WHERE RoleId = ?
                  AND LTRIM(RTRIM(ISNULL(IsActive, ''))) IN ('1', 'true', 'yes')
                  AND NULLIF(LTRIM(RTRIM(ISNULL(FeatureId, ''))), '') IS NOT NULL
                ORDER BY FeatureId
                """, String.class, role.roleId());
        return new RoleState(role.roleId(), role.roleName(), activeIds);
    }

    @Transactional
    public synchronized RoleState save(String roleId, SaveRequest request, String actor) {
        RoleRow role = findRole(roleId);
        if (role == null) {
            throw new InvalidFilterException("Role not found.");
        }

        Map<String, FeatureRow> features = activeFeatureMap();
        Set<String> desired = new LinkedHashSet<>();
        if (request != null && request.activeFeatureIds() != null) {
            for (String raw : request.activeFeatureIds()) {
                String key = normalizeFeatureId(raw);
                if (key != null && features.containsKey(key)) {
                    desired.add(key);
                }
            }
        }

        List<Map<String, Object>> existingRows = jdbc.queryForList("""
                SELECT _id, RoleFeatureMappingId, FeatureId, IsActive
                FROM dbo.RoleFeatureMapping
                WHERE RoleId = ?
                """, role.roleId());
        Map<String, Map<String, Object>> existingByFeature = new LinkedHashMap<>();
        for (Map<String, Object> row : existingRows) {
            String key = normalizeFeatureId(value(row, "FeatureId"));
            if (key != null) {
                existingByFeature.putIfAbsent(key, row);
            }
        }

        String now = nowIso();
        String by = actor == null || actor.isBlank() ? "Admin" : actor.trim();
        int nextMappingNumber = nextMappingNumber();

        // Deactivate mappings that currently exist but are not selected.
        for (Map.Entry<String, Map<String, Object>> entry : existingByFeature.entrySet()) {
            if (desired.contains(entry.getKey())) {
                continue;
            }
            if (isActive(value(entry.getValue(), "IsActive"))) {
                jdbc.update("""
                        UPDATE dbo.RoleFeatureMapping
                        SET IsActive = '0', UpdatedBy = ?, UpdatedDate = ?
                        WHERE RoleId = ? AND FeatureId = ?
                        """, by, now, role.roleId(), entry.getValue().get("FeatureId"));
            }
        }

        for (String featureKey : desired) {
            FeatureRow feature = features.get(featureKey);
            Map<String, Object> existing = existingByFeature.get(featureKey);
            if (existing != null) {
                if (!isActive(value(existing, "IsActive"))) {
                    jdbc.update("""
                            UPDATE dbo.RoleFeatureMapping
                            SET IsActive = '1', UpdatedBy = ?, UpdatedDate = ?
                            WHERE RoleId = ? AND FeatureId = ?
                            """, by, now, role.roleId(), feature.featureId());
                }
                continue;
            }

            String rowId = nextRowId();
            String mappingId = String.format("RFM%04d", nextMappingNumber++);
            jdbc.update("""
                    INSERT INTO dbo.RoleFeatureMapping
                    (_id, RoleFeatureMappingId, RoleId, ModuleId, ModuleName, FeatureId,
                     FeatureName, AliasFeatureId, TenantId, TenantName, CreatedBy, CreatedDate,
                     IsSync, Readonly, SyncDate, IsActive)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, '0', '0', ?, '1')
                    """,
                    rowId, mappingId, role.roleId(), feature.moduleId(), feature.moduleName(),
                    feature.featureId(), feature.featureName(), feature.aliasFeatureId(),
                    feature.tenantId(), feature.tenantName(), by, now, EMPTY_LEGACY_DATE);
        }

        return roleState(role.roleId());
    }

    /**
     * Active feature aliases for the given signed-in user, read from the
     * shared RoleFeatureMapping table. Used by the workspace shell and by
     * feature-gated attendance-report access.
     */
    @Transactional(readOnly = true)
    public Set<String> activeFeatureAliases(String username) {
        String roleId = resolveRoleId(username);
        if (roleId == null) {
            return Set.of();
        }
        List<String> rows = jdbc.queryForList("""
                SELECT DISTINCT UPPER(LTRIM(RTRIM(
                           COALESCE(NULLIF(LTRIM(RTRIM(m.AliasFeatureId)), ''), f.AliasFeatureId)
                       ))) AS alias
                FROM dbo.RoleFeatureMapping m
                LEFT JOIN dbo.Feature f ON f.FeatureId = m.FeatureId
                WHERE m.RoleId = ?
                  AND LTRIM(RTRIM(ISNULL(m.IsActive, ''))) IN ('1', 'true', 'yes')
                  AND (f.FeatureId IS NULL
                       OR LTRIM(RTRIM(ISNULL(f.IsActive, ''))) IN ('1', 'true', 'yes'))
                """, String.class, roleId);
        Set<String> aliases = new LinkedHashSet<>();
        for (String value : rows) {
            String normalized = normalizeAlias(value);
            if (normalized != null) {
                aliases.add(normalized);
            }
        }
        return aliases;
    }

    /**
     * Effective role id for a user. Uses UserDetails.RoleId first, then falls
     * back to the matching active Role row by trimmed role name.
     */
    public String resolveRoleId(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT TOP 1 u.RoleId, u.RoleName
                FROM dbo.UserDetails u
                WHERE LOWER(LTRIM(RTRIM(ISNULL(u.UserName, '')))) = LOWER(?)
                  AND LTRIM(RTRIM(ISNULL(u.IsActive, ''))) IN ('1', 'true', 'yes')
                ORDER BY CASE WHEN LTRIM(RTRIM(ISNULL(u.RoleId, ''))) <> '' THEN 0 ELSE 1 END, u._id
                """, username.trim());
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        String roleId = trim(value(row, "RoleId"));
        if (roleId != null) {
            return roleId;
        }
        String roleName = trim(value(row, "RoleName"));
        if (roleName == null) {
            return null;
        }
        List<String> matched = jdbc.queryForList("""
                SELECT TOP 1 RoleId FROM dbo.Role
                WHERE LOWER(LTRIM(RTRIM(ISNULL(RoleName, '')))) = LOWER(?)
                  AND LTRIM(RTRIM(ISNULL(IsActive, ''))) IN ('1', 'true', 'yes')
                ORDER BY RoleId
                """, String.class, roleName);
        return matched.isEmpty() ? null : trim(matched.get(0));
    }

    // -------------------------------------------------------------- queries

    private List<RoleOption> activeRoles() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT r.RoleId, r.RoleName, COUNT(DISTINCT u._id) AS UserCount
                FROM dbo.Role r
                LEFT JOIN dbo.UserDetails u
                       ON LTRIM(RTRIM(ISNULL(u.RoleId, ''))) = LTRIM(RTRIM(ISNULL(r.RoleId, '')))
                WHERE LTRIM(RTRIM(ISNULL(r.RoleId, ''))) <> ''
                  AND LTRIM(RTRIM(ISNULL(r.IsActive, ''))) IN ('1', 'true', 'yes')
                GROUP BY r.RoleId, r.RoleName
                ORDER BY LOWER(LTRIM(RTRIM(COALESCE(r.RoleName, '')))), r.RoleId
                """);
        List<RoleOption> roles = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String roleId = trim(value(row, "RoleId"));
            String name = trim(value(row, "RoleName"));
            if (roleId == null || name == null) {
                continue;
            }
            long userCount = 0;
            Object count = row.get("UserCount");
            if (count instanceof Number number) {
                userCount = number.longValue();
            }
            roles.add(new RoleOption(roleId, name, userCount));
        }
        return roles;
    }

    private List<FeatureModule> activeModules() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT FeatureId, ModuleId, ModuleName, FeatureName, AliasFeatureId, IsActive
                FROM dbo.Feature
                ORDER BY ModuleId, FeatureId
                """);
        Map<String, List<FeatureOption>> grouped = new LinkedHashMap<>();
        Map<String, String> moduleNames = new LinkedHashMap<>();
        Set<String> seenFeatureIds = new LinkedHashSet<>();
        for (Map<String, Object> row : rows) {
            if (!isActive(value(row, "IsActive"))) {
                continue;
            }
            String featureId = trim(value(row, "FeatureId"));
            String moduleId = trim(value(row, "ModuleId"));
            if (featureId == null || moduleId == null || !seenFeatureIds.add(featureId)) {
                continue;
            }
            String moduleName = trim(value(row, "ModuleName"));
            String featureName = trim(value(row, "FeatureName"));
            String alias = trim(value(row, "AliasFeatureId"));
            moduleNames.putIfAbsent(moduleId, moduleName == null ? moduleId : moduleName);
            grouped.computeIfAbsent(moduleId, ignored -> new ArrayList<>())
                    .add(new FeatureOption(
                            featureId,
                            moduleId,
                            moduleName == null ? moduleId : moduleName,
                            featureName == null ? featureId : featureName,
                            alias == null ? "" : alias,
                            true));
        }
        List<FeatureModule> modules = new ArrayList<>();
        grouped.forEach((moduleId, features) -> {
            features.sort(Comparator.comparing(FeatureOption::featureId));
            modules.add(new FeatureModule(moduleId, moduleNames.get(moduleId), List.copyOf(features)));
        });
        return modules;
    }

    private Map<String, FeatureRow> activeFeatureMap() {
        Map<String, FeatureRow> map = new LinkedHashMap<>();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT FeatureId, ModuleId, ModuleName, FeatureName, AliasFeatureId,
                       TenantId, TenantName, IsActive
                FROM dbo.Feature
                ORDER BY ModuleId, FeatureId
                """);
        for (Map<String, Object> row : rows) {
            if (!isActive(value(row, "IsActive"))) {
                continue;
            }
            String featureId = trim(value(row, "FeatureId"));
            String key = normalizeFeatureId(featureId);
            if (featureId == null || key == null) {
                continue;
            }
            String moduleId = trim(value(row, "ModuleId"));
            String moduleName = trim(value(row, "ModuleName"));
            String featureName = trim(value(row, "FeatureName"));
            String alias = trim(value(row, "AliasFeatureId"));
            String tenantId = trim(value(row, "TenantId"));
            String tenantName = trim(value(row, "TenantName"));
            map.put(key, new FeatureRow(
                    featureId,
                    moduleId == null ? "" : moduleId,
                    moduleName == null ? "" : moduleName,
                    featureName == null ? featureId : featureName,
                    alias == null ? "" : alias,
                    tenantId == null ? "" : tenantId,
                    tenantName == null ? "" : tenantName));
        }
        return map;
    }

    private RoleRow findRole(String roleId) {
        String target = trim(roleId);
        if (target == null) {
            return null;
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT TOP 1 RoleId, RoleName
                FROM dbo.Role
                WHERE LTRIM(RTRIM(ISNULL(RoleId, ''))) = ?
                """, target);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        String id = trim(value(row, "RoleId"));
        String name = trim(value(row, "RoleName"));
        return new RoleRow(id, name == null ? id : name);
    }

    private int nextMappingNumber() {
        Integer max = jdbc.queryForObject("""
                SELECT MAX(TRY_CAST(SUBSTRING(RoleFeatureMappingId, 4, 20) AS INT))
                FROM dbo.RoleFeatureMapping
                WHERE LTRIM(RTRIM(ISNULL(RoleFeatureMappingId, ''))) LIKE 'RFM%'
                """, Integer.class);
        return max == null ? 1 : max + 1;
    }

    private static String nextRowId() {
        long stamp = System.currentTimeMillis();
        int random = ThreadLocalRandom.current().nextInt(100_000);
        return String.valueOf(stamp) + String.format("%05d", random);
    }

    private String nowIso() {
        return OffsetDateTime.now(ZoneOffset.UTC).format(ISO_FORMAT);
    }

    private static String value(Map<String, Object> row, String key) {
        Object raw = row.get(key);
        return raw == null ? "" : String.valueOf(raw);
    }

    private static String normalizeFeatureId(String raw) {
        String trimmed = trim(raw);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    private static String normalizeAlias(String raw) {
        String trimmed = trim(raw);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    private static String trim(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean isActive(String value) {
        String trimmed = trim(value);
        if (trimmed == null) {
            return false;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        return lower.equals("1") || lower.equals("true") || lower.equals("yes");
    }

    private record RoleRow(String roleId, String roleName) {
    }

    private record FeatureRow(
            String featureId,
            String moduleId,
            String moduleName,
            String featureName,
            String aliasFeatureId,
            String tenantId,
            String tenantName
    ) {
    }
}
