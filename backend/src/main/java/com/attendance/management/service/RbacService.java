package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileFeatureCatalogDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.dto.RbacModuleDto;
import com.attendance.management.dto.RbacUserOverrideDto;
import com.attendance.management.dto.RolePermissionSaveRequest;
import com.attendance.management.dto.RolePermissionsDto;
import com.attendance.management.dto.TenantDto;
import com.attendance.management.dto.UserPermissionsAuditDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.exception.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * Read-only RBAC and tenant queries plus the transactional Role Features save.
 *
 * <p>Source tables are the flattened legacy Admin Panel tables:
 * dbo.Tenants, dbo.Role, dbo.Module, dbo.Feature, dbo.RoleFeatureMapping and
 * dbo.UserFeatureMapping. RoleFeatureMapping.IsActive is the grant flag;
 * a missing row or IsActive != true means the role does not have the feature.
 * Only active features can be effectively granted.</p>
 */
@Service
public class RbacService {

    private static final DateTimeFormatter NOW_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");
    private static final String SOURCE_ROLE = "ROLE";
    private static final String SOURCE_USER = "USER_GRANT";

    private final JdbcTemplate jdbc;

    public RbacService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /* ------------------------------------------------------------------ */
    /* Tenants                                                             */
    /* ------------------------------------------------------------------ */

    @Transactional(readOnly = true)
    public List<TenantDto> tenants() {
        return jdbc.query("""
                SELECT _id, TenantId, TenantName
                FROM dbo.Tenants
                ORDER BY TenantName
                """, (rs, rowNum) -> new TenantDto(
                text(rs.getString("_id")),
                text(rs.getString("TenantId")),
                text(rs.getString("TenantName"))));
    }

    /* ------------------------------------------------------------------ */
    /* Admin Role Features                                                 */
    /* ------------------------------------------------------------------ */

    @Transactional(readOnly = true)
    public RolePermissionsDto rolePermissions(String roleId, String search, String moduleId) {
        RoleRow role = findRoleById(roleId);
        if (role == null) {
            throw new ResourceNotFoundException("Role not found.");
        }
        String tenantId = trim(role.tenantId());
        String tenantName = trim(role.tenantName());
        List<ModuleRow> modules = modules(tenantId);
        List<FeatureRow> features = features(tenantId);
        Map<String, MappingRow> roleMappings = roleMappings(role.roleId(), tenantId);

        Map<String, RbacFeatureDto> granted = roleGrants(features, roleMappings);
        List<RbacModuleDto> moduleRows = buildModules(
                modules, features, granted, true, search, moduleId, false);
        int grantedCount = (int) granted.size();
        int activeFeatures = (int) features.stream().filter(FeatureRow::active).count();

        return new RolePermissionsDto(
                text(role.roleId()),
                text(role.roleName()),
                tenantId,
                tenantName,
                role.active(),
                grantedCount,
                features.size(),
                activeFeatures,
                moduleRows);
    }

    @Transactional
    public RolePermissionsDto saveRolePermissions(String roleId, RolePermissionSaveRequest request) {
        RoleRow role = findRoleById(roleId);
        if (role == null) {
            throw new ResourceNotFoundException("Role not found.");
        }
        if (!role.active()) {
            throw new InvalidFilterException("Role is inactive.");
        }
        String tenantId = trim(role.tenantId());
        String tenantName = trim(role.tenantName());
        if (tenantId.isEmpty()) {
            throw new InvalidFilterException("Role has no tenant.");
        }

        String requestedModule = request == null ? "" : trim(request.moduleId());
        if (!requestedModule.isEmpty() && !moduleExists(tenantId, requestedModule)) {
            throw new InvalidFilterException("Module does not belong to the role tenant.");
        }

        List<FeatureRow> features = features(tenantId);
        Map<String, FeatureRow> byFeatureId = features.stream()
                .collect(Collectors.toMap(
                        row -> featureKey(row.featureId()),
                        row -> row,
                        (left, right) -> left,
                        LinkedHashMap::new));

        Set<String> selected = new LinkedHashSet<>();
        if (request != null && request.featureIds() != null) {
            for (String raw : request.featureIds()) {
                String id = trim(raw);
                if (id.isEmpty()) {
                    continue;
                }
                FeatureRow feature = byFeatureId.get(featureKey(id));
                if (feature == null) {
                    throw new InvalidFilterException(
                            "Feature " + id + " does not belong to the role tenant.");
                }
                if (!feature.active()) {
                    throw new InvalidFilterException(
                            "Feature " + id + " is inactive and cannot be granted.");
                }
                if (!requestedModule.isEmpty()
                        && !equalsIgnoreCase(feature.moduleId(), requestedModule)) {
                    throw new InvalidFilterException(
                            "Feature " + id + " does not belong to module " + requestedModule + ".");
                }
                selected.add(feature.featureId());
            }
        }

        String now = nowIso();
        int revoked;
        if (requestedModule.isEmpty()) {
            revoked = jdbc.update("""
                    UPDATE dbo.RoleFeatureMapping
                    SET IsActive = '0', UpdatedBy = 'Admin', UpdatedDate = ?, IsSync = '0'
                    WHERE RoleId = ? AND TenantId = ?
                    """, now, role.roleId(), tenantId);
        } else {
            revoked = jdbc.update("""
                    UPDATE dbo.RoleFeatureMapping
                    SET IsActive = '0', UpdatedBy = 'Admin', UpdatedDate = ?, IsSync = '0'
                    WHERE RoleId = ? AND TenantId = ? AND ModuleId = ?
                    """, now, role.roleId(), tenantId, requestedModule);
        }

        for (String featureId : selected) {
            FeatureRow feature = byFeatureId.get(featureKey(featureId));
            int updated = jdbc.update("""
                    UPDATE dbo.RoleFeatureMapping
                    SET IsActive = '1', UpdatedBy = 'Admin', UpdatedDate = ?, IsSync = '0'
                    WHERE RoleId = ? AND TenantId = ? AND FeatureId = ?
                    """, now, role.roleId(), tenantId, feature.featureId());
            if (updated == 0) {
                jdbc.update("""
                        INSERT INTO dbo.RoleFeatureMapping
                        (_id, AliasFeatureId, CreatedBy, CreatedDate, FeatureId, FeatureName,
                         IsActive, IsSync, ModuleId, ModuleName, Readonly,
                         RoleFeatureMappingId, RoleId, TenantId, TenantName)
                        VALUES (?, ?, 'Admin', ?, ?, ?, '1', '0', ?, ?, '0', ?, ?, ?, ?)
                        """,
                        newRowId(),
                        text(feature.aliasFeatureId()),
                        now,
                        feature.featureId(),
                        text(feature.featureName()),
                        text(feature.moduleId()),
                        text(feature.moduleName()),
                        nextMappingId(),
                        role.roleId(),
                        tenantId,
                        tenantName);
            }
        }

        return rolePermissions(role.roleId(), null, null);
    }

    /* ------------------------------------------------------------------ */
    /* Mobile effective permissions / catalog                              */
    /* ------------------------------------------------------------------ */

    @Transactional(readOnly = true)
    public EffectivePermissionsDto effectivePermissions(String username) {
        Resolution resolution = resolveForMobile(username);
        EffectiveResult effective = effective(resolution);
        return new EffectivePermissionsDto(
                resolution.user().id(),
                resolution.user().username(),
                displayName(resolution.user()),
                text(resolution.role() == null ? null : resolution.role().roleId()),
                text(resolution.role() == null ? null : resolution.role().roleName()),
                resolution.tenantId(),
                resolution.tenantName(),
                resolution.user().active(),
                resolution.user().superUser(),
                effective.granted().size(),
                (int) resolution.features().stream().filter(FeatureRow::active).count(),
                effective.granted().values().stream()
                        .sorted(featureComparator())
                        .toList());
    }

    @Transactional(readOnly = true)
    public MobileFeatureCatalogDto featureCatalog(String username, String search, String moduleId) {
        Resolution resolution = resolveForMobile(username);
        EffectiveResult effective = effective(resolution);
        List<ModuleRow> modules = modules(resolution.tenantId());
        List<RbacModuleDto> moduleRows = buildModules(
                modules,
                resolution.features(),
                effective.granted(),
                false,
                search,
                moduleId,
                true);
        int activeFeatures = (int) resolution.features().stream().filter(FeatureRow::active).count();
        return new MobileFeatureCatalogDto(
                resolution.user().username(),
                text(resolution.role() == null ? null : resolution.role().roleId()),
                text(resolution.role() == null ? null : resolution.role().roleName()),
                resolution.tenantId(),
                resolution.tenantName(),
                resolution.role() != null && resolution.role().active(),
                effective.granted().size(),
                activeFeatures,
                moduleRows);
    }

    /* ------------------------------------------------------------------ */
    /* Admin user audit                                                    */
    /* ------------------------------------------------------------------ */

    @Transactional(readOnly = true)
    public UserPermissionsAuditDto userPermissions(String username) {
        UserRow user = findUser(username);
        if (user == null) {
            throw new ResourceNotFoundException("User not found.");
        }
        Resolution resolution = resolve(user);
        EffectiveResult effective = effective(resolution);
        List<RbacFeatureDto> roleGrants = roleGrants(
                resolution.features(), resolution.roleMappings())
                .values().stream().sorted(featureComparator()).toList();
        List<RbacUserOverrideDto> overrides = overrideAudit(
                resolution.overrides(), resolution.features());

        return new UserPermissionsAuditDto(
                user.id(),
                user.username(),
                displayName(user),
                text(resolution.role() == null ? null : resolution.role().roleId()),
                text(resolution.role() == null ? null : resolution.role().roleName()),
                resolution.tenantId(),
                resolution.tenantName(),
                user.active(),
                resolution.role() != null && resolution.role().active(),
                user.superUser(),
                roleGrants.size(),
                effective.granted().size(),
                roleGrants,
                overrides,
                effective.granted().values().stream().sorted(featureComparator()).toList());
    }

    /* ------------------------------------------------------------------ */
    /* Resolution                                                          */
    /* ------------------------------------------------------------------ */

    private Resolution resolveForMobile(String username) {
        UserRow user = findUser(username);
        if (user == null || !user.active()) {
            throw new InvalidCredentialsException();
        }
        return resolve(user);
    }

    private Resolution resolve(UserRow user) {
        RoleRow role = findRole(user);
        String tenantId = role != null && !trim(role.tenantId()).isEmpty()
                ? trim(role.tenantId())
                : trim(user.tenantId());
        String tenantName = role != null && !trim(role.tenantName()).isEmpty()
                ? trim(role.tenantName())
                : trim(user.tenantName());
        List<FeatureRow> features = features(tenantId);
        Map<String, MappingRow> roleMappings =
                role != null && role.active() && !tenantId.isEmpty()
                        ? roleMappings(role.roleId(), tenantId)
                        : Map.of();
        List<OverrideRow> overrides = overrides(user.username(), tenantId);
        return new Resolution(user, role, tenantId, tenantName, features, roleMappings, overrides);
    }

    private EffectiveResult effective(Resolution resolution) {
        Map<String, RbacFeatureDto> roleGranted = roleGrants(
                resolution.features(), resolution.roleMappings());
        Map<String, RbacFeatureDto> granted = new LinkedHashMap<>(roleGranted);
        Map<String, FeatureRow> byFeatureId = resolution.features().stream()
                .collect(Collectors.toMap(
                        row -> featureKey(row.featureId()),
                        row -> row,
                        (left, right) -> left,
                        LinkedHashMap::new));

        Set<String> userGrants = new LinkedHashSet<>();
        Set<String> userRevokes = new LinkedHashSet<>();
        for (OverrideRow override : resolution.overrides()) {
            FeatureRow feature = byFeatureId.get(featureKey(override.featureId()));
            if (!overrideValid(override, feature)) {
                continue;
            }
            if (override.active()) {
                userGrants.add(feature.featureId());
            } else {
                userRevokes.add(feature.featureId());
            }
        }

        for (String featureId : userGrants) {
            FeatureRow feature = byFeatureId.get(featureKey(featureId));
            granted.put(feature.featureId(), dto(feature, true, false, SOURCE_USER));
        }
        for (String featureId : userRevokes) {
            if (!userGrants.contains(featureId)) {
                granted.remove(featureId);
            }
        }

        return new EffectiveResult(roleGranted, granted);
    }

    private Map<String, RbacFeatureDto> roleGrants(
            List<FeatureRow> features,
            Map<String, MappingRow> roleMappings) {
        Map<String, RbacFeatureDto> granted = new LinkedHashMap<>();
        for (FeatureRow feature : features) {
            if (!feature.active()) {
                continue;
            }
            MappingRow mapping = roleMappings.get(featureKey(feature.featureId()));
            if (mapping != null && mapping.active()) {
                granted.put(feature.featureId(),
                        dto(feature, true, mapping.readOnly(), SOURCE_ROLE));
            }
        }
        return granted;
    }

    private List<RbacUserOverrideDto> overrideAudit(
            List<OverrideRow> overrides,
            List<FeatureRow> features) {
        Map<String, FeatureRow> byFeatureId = features.stream()
                .collect(Collectors.toMap(
                        row -> featureKey(row.featureId()),
                        row -> row,
                        (left, right) -> left,
                        LinkedHashMap::new));
        List<RbacUserOverrideDto> result = new ArrayList<>();
        for (OverrideRow override : overrides) {
            FeatureRow feature = byFeatureId.get(featureKey(override.featureId()));
            String reason = overrideReason(override, feature);
            result.add(new RbacUserOverrideDto(
                    text(override.id()),
                    text(override.featureId()),
                    text(override.aliasFeatureId()),
                    text(override.featureName()),
                    text(override.moduleId()),
                    text(override.moduleName()),
                    override.active(),
                    reason == null,
                    reason));
        }
        return result;
    }

    private boolean overrideValid(OverrideRow override, FeatureRow feature) {
        return overrideReason(override, feature) == null;
    }

    private String overrideReason(OverrideRow override, FeatureRow feature) {
        if (trim(override.featureId()).isEmpty()) {
            return "Missing FeatureId.";
        }
        if (feature == null) {
            return "Feature does not exist in the user's tenant.";
        }
        if (!feature.active()) {
            return "Feature is inactive.";
        }
        if (!trim(override.aliasFeatureId()).isEmpty()
                && !equalsIgnoreCase(override.aliasFeatureId(), feature.aliasFeatureId())) {
            return "Alias does not match the feature catalog.";
        }
        if (!trim(override.moduleId()).isEmpty()
                && !equalsIgnoreCase(override.moduleId(), feature.moduleId())) {
            return "Module does not match the feature catalog.";
        }
        return null;
    }

    /* ------------------------------------------------------------------ */
    /* Queries                                                             */
    /* ------------------------------------------------------------------ */

    private UserRow findUser(String username) {
        String normalized = trim(username);
        if (normalized.isEmpty()) {
            return null;
        }
        List<UserRow> rows = jdbc.query("""
                SELECT _id, UserName, FirstName, LastName, RoleId, RoleName,
                       TenantId, TenantName, IsActive, IsSuperUser
                FROM dbo.UserDetails
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                """, (rs, rowNum) -> new UserRow(
                text(rs.getString("_id")),
                text(rs.getString("UserName")),
                text(rs.getString("FirstName")),
                text(rs.getString("LastName")),
                text(rs.getString("RoleId")),
                text(rs.getString("RoleName")),
                text(rs.getString("TenantId")),
                text(rs.getString("TenantName")),
                parseActive(rs.getString("IsActive")),
                parseActive(rs.getString("IsSuperUser"))), normalized);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private RoleRow findRole(UserRow user) {
        if (!trim(user.roleId()).isEmpty()) {
            RoleRow byId = findRoleById(user.roleId());
            if (byId != null) {
                return byId;
            }
        }
        String roleName = trim(user.roleName());
        if (roleName.isEmpty()) {
            return null;
        }
        String tenantId = trim(user.tenantId());
        List<RoleRow> rows;
        if (tenantId.isEmpty()) {
            rows = jdbc.query("""
                    SELECT RoleId, RoleName, IsActive, TenantId, TenantName
                    FROM dbo.Role
                    WHERE LOWER(LTRIM(RTRIM(RoleName))) = LOWER(?)
                    """, (rs, rowNum) -> roleRow(rs), roleName);
        } else {
            rows = jdbc.query("""
                    SELECT RoleId, RoleName, IsActive, TenantId, TenantName
                    FROM dbo.Role
                    WHERE LOWER(LTRIM(RTRIM(RoleName))) = LOWER(?) AND TenantId = ?
                    """, (rs, rowNum) -> roleRow(rs), roleName, tenantId);
        }
        return rows.size() == 1 ? rows.get(0) : null;
    }

    private RoleRow findRoleById(String roleId) {
        String id = trim(roleId);
        if (id.isEmpty()) {
            return null;
        }
        List<RoleRow> rows = jdbc.query("""
                SELECT RoleId, RoleName, IsActive, TenantId, TenantName
                FROM dbo.Role
                WHERE RoleId = ?
                """, (rs, rowNum) -> roleRow(rs), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private RoleRow roleRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new RoleRow(
                text(rs.getString("RoleId")),
                text(rs.getString("RoleName")),
                parseActive(rs.getString("IsActive")),
                text(rs.getString("TenantId")),
                text(rs.getString("TenantName")));
    }

    private List<ModuleRow> modules(String tenantId) {
        if (trim(tenantId).isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT _id, ModuleId, ModuleName, IsActive, TenantId, TenantName
                FROM dbo.Module
                WHERE TenantId = ?
                ORDER BY ModuleId
                """, (rs, rowNum) -> new ModuleRow(
                text(rs.getString("_id")),
                text(rs.getString("ModuleId")),
                text(rs.getString("ModuleName")),
                parseActive(rs.getString("IsActive")),
                text(rs.getString("TenantId")),
                text(rs.getString("TenantName"))), tenantId);
    }

    private List<FeatureRow> features(String tenantId) {
        if (trim(tenantId).isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT _id, FeatureId, AliasFeatureId, FeatureName, ModuleId, ModuleName,
                       IsActive, TenantId, TenantName
                FROM dbo.Feature
                WHERE TenantId = ?
                ORDER BY ModuleId, FeatureId
                """, (rs, rowNum) -> new FeatureRow(
                text(rs.getString("_id")),
                text(rs.getString("FeatureId")),
                text(rs.getString("AliasFeatureId")),
                text(rs.getString("FeatureName")),
                text(rs.getString("ModuleId")),
                text(rs.getString("ModuleName")),
                parseActive(rs.getString("IsActive")),
                text(rs.getString("TenantId")),
                text(rs.getString("TenantName"))), tenantId);
    }

    private Map<String, MappingRow> roleMappings(String roleId, String tenantId) {
        if (trim(roleId).isEmpty() || trim(tenantId).isEmpty()) {
            return Map.of();
        }
        List<MappingRow> rows = jdbc.query("""
                SELECT FeatureId, IsActive, Readonly
                FROM dbo.RoleFeatureMapping
                WHERE RoleId = ? AND TenantId = ?
                """, (rs, rowNum) -> new MappingRow(
                text(rs.getString("FeatureId")),
                parseActive(rs.getString("IsActive")),
                parseActive(rs.getString("Readonly"))), roleId, tenantId);
        Map<String, MappingRow> result = new LinkedHashMap<>();
        for (MappingRow row : rows) {
            String key = featureKey(row.featureId());
            MappingRow current = result.get(key);
            if (current == null || (!current.active() && row.active())) {
                result.put(key, row);
            } else if (current.readOnly() != row.readOnly() && row.readOnly()) {
                result.put(key, new MappingRow(row.featureId(), current.active(), true));
            }
        }
        return result;
    }

    private List<OverrideRow> overrides(String username, String tenantId) {
        if (trim(username).isEmpty() || trim(tenantId).isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT _id, UserName, RoleId, RoleName, TenantId, FeatureId,
                       AliasFeatureId, FeatureName, ModuleId, ModuleName, IsActive
                FROM dbo.UserFeatureMapping
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                ORDER BY CreatedDate
                """, (rs, rowNum) -> new OverrideRow(
                text(rs.getString("_id")),
                text(rs.getString("UserName")),
                text(rs.getString("RoleId")),
                text(rs.getString("RoleName")),
                text(rs.getString("TenantId")),
                text(rs.getString("FeatureId")),
                text(rs.getString("AliasFeatureId")),
                text(rs.getString("FeatureName")),
                text(rs.getString("ModuleId")),
                text(rs.getString("ModuleName")),
                parseActive(rs.getString("IsActive"))), username).stream()
                .filter(row -> equalsIgnoreCase(row.tenantId(), tenantId))
                .toList();
    }

    private boolean moduleExists(String tenantId, String moduleId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM dbo.Module WHERE TenantId = ? AND ModuleId = ?
                """, Integer.class, tenantId, moduleId);
        return count != null && count > 0;
    }

    /* ------------------------------------------------------------------ */
    /* DTO builders                                                        */
    /* ------------------------------------------------------------------ */

    private List<RbacModuleDto> buildModules(
            List<ModuleRow> modules,
            List<FeatureRow> features,
            Map<String, RbacFeatureDto> granted,
            boolean includeInactiveFeatures,
            String search,
            String moduleFilter,
            boolean activeModulesOnly) {
        String needle = trim(search).toLowerCase(Locale.ROOT);
        String requestedModule = trim(moduleFilter);
        Map<String, List<FeatureRow>> byModule = features.stream()
                .collect(Collectors.groupingBy(
                        row -> featureKey(row.moduleId()),
                        LinkedHashMap::new,
                        Collectors.toList()));
        Map<String, ModuleRow> knownModules = modules.stream()
                .collect(Collectors.toMap(
                        row -> featureKey(row.moduleId()),
                        row -> row,
                        (left, right) -> left,
                        LinkedHashMap::new));
        for (FeatureRow feature : features) {
            knownModules.computeIfAbsent(featureKey(feature.moduleId()),
                    ignored -> new ModuleRow(null, feature.moduleId(), feature.moduleName(),
                            true, feature.tenantId(), feature.tenantName()));
        }

        List<RbacModuleDto> result = new ArrayList<>();
        knownModules.values().stream()
                .sorted(Comparator.comparing(row -> text(row.moduleId())))
                .forEach(module -> {
                    if (activeModulesOnly && !module.active()) {
                        return;
                    }
                    if (!requestedModule.isEmpty()
                            && !equalsIgnoreCase(module.moduleId(), requestedModule)) {
                        return;
                    }
                    List<FeatureRow> moduleFeatures = byModule.getOrDefault(
                            featureKey(module.moduleId()), List.of());
                    List<RbacFeatureDto> visible = new ArrayList<>();
                    for (FeatureRow feature : moduleFeatures) {
                        if (!includeInactiveFeatures && !feature.active()) {
                            continue;
                        }
                        if (!needle.isEmpty() && !matchesSearch(feature, needle)) {
                            continue;
                        }
                        RbacFeatureDto grant = granted.get(featureKey(feature.featureId()));
                        boolean isGranted = feature.active() && grant != null;
                        visible.add(dto(feature, isGranted, grant != null && grant.readOnly(),
                                isGranted ? grant.source() : null));
                    }
                    if (!needle.isEmpty() && visible.isEmpty()) {
                        return;
                    }
                    int grantedCount = (int) moduleFeatures.stream()
                            .filter(FeatureRow::active)
                            .filter(feature -> granted.containsKey(featureKey(feature.featureId())))
                            .count();
                    int activeFeatures = (int) moduleFeatures.stream()
                            .filter(FeatureRow::active)
                            .count();
                    result.add(new RbacModuleDto(
                            text(module.id()),
                            text(module.moduleId()),
                            text(module.moduleName()),
                            module.active(),
                            grantedCount,
                            moduleFeatures.size(),
                            activeFeatures,
                            visible.stream().sorted(featureComparator()).toList()));
                });
        return result;
    }

    private static boolean matchesSearch(FeatureRow feature, String needle) {
        return contains(feature.featureName(), needle)
                || contains(feature.aliasFeatureId(), needle)
                || contains(feature.moduleName(), needle);
    }

    private static RbacFeatureDto dto(
            FeatureRow feature,
            boolean granted,
            boolean readOnly,
            String source) {
        return new RbacFeatureDto(
                text(feature.id()),
                text(feature.featureId()),
                text(feature.aliasFeatureId()),
                text(feature.featureName()),
                text(feature.moduleId()),
                text(feature.moduleName()),
                feature.active(),
                granted,
                readOnly,
                source);
    }

    private static Comparator<RbacFeatureDto> featureComparator() {
        return Comparator.comparing((RbacFeatureDto row) -> text(row.moduleId()))
                .thenComparing(row -> text(row.featureId()));
    }

    /* ------------------------------------------------------------------ */
    /* Helpers                                                             */
    /* ------------------------------------------------------------------ */

    private static String nextMappingId() {
        return "RFM" + String.format("%06d",
                ThreadLocalRandom.current().nextInt(100000, 1000000));
    }

    private static String newRowId() {
        return String.valueOf(System.currentTimeMillis())
                + String.format("%03d", ThreadLocalRandom.current().nextInt(0, 1000));
    }

    private static String nowIso() {
        return OffsetDateTime.now().format(NOW_FORMAT);
    }

    private static String displayName(UserRow user) {
        String combined = (text(user.firstName()) + " " + text(user.lastName())).trim();
        return combined.isEmpty() ? user.username() : combined;
    }

    private static String featureKey(String value) {
        return text(value).toUpperCase(Locale.ROOT);
    }

    private static boolean parseActive(String value) {
        String normalized = trim(value);
        return "1".equals(normalized)
                || "true".equalsIgnoreCase(normalized)
                || "yes".equalsIgnoreCase(normalized);
    }

    private static boolean equalsIgnoreCase(String left, String right) {
        return trim(left).equalsIgnoreCase(trim(right));
    }

    private static boolean contains(String value, String needle) {
        return text(value).toLowerCase(Locale.ROOT).contains(needle);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String text(String value) {
        String trimmed = trim(value);
        return trimmed.isEmpty() ? null : trimmed;
    }

    /* ------------------------------------------------------------------ */
    /* Internal rows                                                       */
    /* ------------------------------------------------------------------ */

    private record UserRow(String id,
                           String username,
                           String firstName,
                           String lastName,
                           String roleId,
                           String roleName,
                           String tenantId,
                           String tenantName,
                           boolean active,
                           boolean superUser) {
    }

    private record RoleRow(String roleId,
                           String roleName,
                           boolean active,
                           String tenantId,
                           String tenantName) {
    }

    private record ModuleRow(String id,
                             String moduleId,
                             String moduleName,
                             boolean active,
                             String tenantId,
                             String tenantName) {
    }

    private record FeatureRow(String id,
                              String featureId,
                              String aliasFeatureId,
                              String featureName,
                              String moduleId,
                              String moduleName,
                              boolean active,
                              String tenantId,
                              String tenantName) {
    }

    private record MappingRow(String featureId, boolean active, boolean readOnly) {
    }

    private record OverrideRow(String id,
                               String userName,
                               String roleId,
                               String roleName,
                               String tenantId,
                               String featureId,
                               String aliasFeatureId,
                               String featureName,
                               String moduleId,
                               String moduleName,
                               boolean active) {
    }

    private record Resolution(UserRow user,
                              RoleRow role,
                              String tenantId,
                              String tenantName,
                              List<FeatureRow> features,
                              Map<String, MappingRow> roleMappings,
                              List<OverrideRow> overrides) {
    }

    private record EffectiveResult(Map<String, RbacFeatureDto> roleGranted,
                                   Map<String, RbacFeatureDto> granted) {
    }
}
