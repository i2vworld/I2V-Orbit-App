package com.attendance.management.service;

import com.attendance.management.dto.AdminUserInput;
import com.attendance.management.dto.BrandDto;
import com.attendance.management.dto.CatalogRowDto;
import com.attendance.management.dto.RoleDto;
import com.attendance.management.exception.InvalidFilterException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Real, parameterized writes for the Admin workspace (Users, Roles, Brands,
 * Geo, Lookups, Modules and Features). There is no DELETE anywhere: records
 * can be added and edited only, exactly like the source administration UI.
 */
@Service
public class AdminWriteService {

    private static final DateTimeFormatter NOW_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");
    private static final ObjectMapper JSON = new ObjectMapper();

    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher events;

    public AdminWriteService(JdbcTemplate jdbc, ApplicationEventPublisher events) {
        this.jdbc = jdbc;
        this.events = events;
    }

    /* ------------------------------------------------------------------ */
    /* Brands                                                              */
    /* ------------------------------------------------------------------ */

    @Transactional
    public void saveBrand(String id, BrandDto input) {
        String name = requireText(input.name(), "Please enter Brand Name", 200);
        String category = optionalText(input.category(), 200);
        String segment = optionalText(input.segment(), 200);
        String active = input.active() ? "1" : "0";

        if (isBlank(id)) {
            String key = newRowId();
            String brandId = nextId("Brand", "BrandId", "BR", "BR%04d");
            jdbc.update("""
                    INSERT INTO dbo.Brand
                    (_id, BrandId, BrandName, ProductCategoryName, ProductSegment, IsActive,
                     CreatedBy, CreatedDate)
                    VALUES (?, ?, ?, ?, ?, ?, 'Admin', ?)
                    """,
                    key, brandId, jsonText(name), jsonText(category), jsonText(segment),
                    active, nowIso());
            return;
        }

        int updated = jdbc.update("""
                UPDATE dbo.Brand
                SET BrandName = ?, ProductCategoryName = ?, ProductSegment = ?, IsActive = ?,
                    UpdatedBy = 'Admin', UpdatedDate = ?
                WHERE _id = ?
                """,
                jsonText(name), jsonText(category), jsonText(segment), active, nowIso(), id);
        requireUpdated(updated, "Brand");
    }

    /* ------------------------------------------------------------------ */
    /* Geo (units = L2, squads = L3, territories = L4, fots = L5)          */
    /* ------------------------------------------------------------------ */

    @Transactional
    public void saveGeo(String level, String id, CatalogRowDto input) {
        String name = requireText(input.name(), "Please enter a name", 200);
        String code = optionalText(input.code(), 100);
        String parent = requireText(input.parent(), "Please select the parent record", 200);
        String active = input.active() ? "1" : "0";
        boolean create = isBlank(id);

        switch (normaliseLevel(level)) {
            case "units" -> {
                String parentId = lookup("SELECT TOP 1 L1Id FROM dbo.L2 WHERE L1Name = ? AND L1Id <> ''", parent);
                if (create) {
                    String key = newRowId();
                    String rowId = nextId("L2", "L2Id", "L2", "L2%04d");
                    jdbc.update("""
                            INSERT INTO dbo.L2 (_id, L1Id, L1Name, L2Id, L2Name, ShortCode, IsActive,
                                                CreatedBy, CreatedDate)
                            VALUES (?, ?, ?, ?, ?, ?, ?, 'Admin', ?)
                            """, key, parentId, parent, rowId, name, code, active, nowIso());
                } else {
                    requireUpdated(jdbc.update("""
                            UPDATE dbo.L2 SET L1Id = ?, L1Name = ?, L2Name = ?, ShortCode = ?,
                                              IsActive = ?, UpdatedBy = 'Admin', UpdatedDate = ?
                            WHERE _id = ?
                            """, parentId, parent, name, code, active, nowIso(), id), "Unit");
                }
            }
            case "squads" -> {
                String parentId = lookup("SELECT TOP 1 L2Id FROM dbo.L2 WHERE L2Name = ?", parent);
                if (create) {
                    String key = newRowId();
                    String rowId = nextId("L3", "L3Id", "L3", "L3%05d");
                    jdbc.update("""
                            INSERT INTO dbo.L3 (_id, L2Id, L2Name, L3Id, L3Name, L3ErpCode, IsActive,
                                                CreatedBy, CreatedDate)
                            VALUES (?, ?, ?, ?, ?, ?, ?, 'Admin', ?)
                            """, key, parentId, parent, rowId, name, code, active, nowIso());
                } else {
                    requireUpdated(jdbc.update("""
                            UPDATE dbo.L3 SET L2Id = ?, L2Name = ?, L3Name = ?, L3ErpCode = ?,
                                              IsActive = ?, UpdatedBy = 'Admin', UpdatedDate = ?
                            WHERE _id = ?
                            """, parentId, parent, name, code, active, nowIso(), id), "Squad");
                }
            }
            case "territories" -> {
                String parentId = lookup("SELECT TOP 1 L3Id FROM dbo.L3 WHERE L3Name = ?", parent);
                if (create) {
                    String key = newRowId();
                    String rowId = nextId("L4", "L4Id", "L4", "L4%05d");
                    jdbc.update("""
                            INSERT INTO dbo.L4 (_id, L3Id, L3Name, L4Id, L4Name, L4ErpCode, IsActive,
                                                CreatedBy, CreatedDate)
                            VALUES (?, ?, ?, ?, ?, ?, ?, 'Admin', ?)
                            """, key, parentId, parent, rowId, name, code, active, nowIso());
                } else {
                    requireUpdated(jdbc.update("""
                            UPDATE dbo.L4 SET L3Id = ?, L3Name = ?, L4Name = ?, L4ErpCode = ?,
                                              IsActive = ?, UpdatedBy = 'Admin', UpdatedDate = ?
                            WHERE _id = ?
                            """, parentId, parent, name, code, active, nowIso(), id), "Territory");
                }
            }
            case "fots" -> {
                String parentId = lookup("SELECT TOP 1 L4Id FROM dbo.L4 WHERE L4Name = ?", parent);
                if (create) {
                    String key = newRowId();
                    String rowId = nextId("L5", "L5Id", "L5", "L5%04d");
                    jdbc.update("""
                            INSERT INTO dbo.L5 (_id, L4Id, L4Name, L5Id, L5Name, L5ErpCode, IsActive,
                                                CreatedBy, CreatedDate)
                            VALUES (?, ?, ?, ?, ?, ?, ?, 'Admin', ?)
                            """, key, parentId, parent, rowId, name, code, active, nowIso());
                } else {
                    requireUpdated(jdbc.update("""
                            UPDATE dbo.L5 SET L4Id = ?, L4Name = ?, L5Name = ?, L5ErpCode = ?,
                                              IsActive = ?, UpdatedBy = 'Admin', UpdatedDate = ?
                            WHERE _id = ?
                            """, parentId, parent, name, code, active, nowIso(), id), "FOT");
                }
            }
            default -> throw new InvalidFilterException(
                    "Unknown geo level '" + level + "'. Use units, squads, territories or fots.");
        }
    }

    /* ------------------------------------------------------------------ */
    /* Lookups                                                             */
    /* ------------------------------------------------------------------ */

    @Transactional
    public void saveLookupCategory(String id, CatalogRowDto input) {
        String name = requireText(input.name(), "Please enter Lookup Category Name", 200);
        String active = input.active() ? "1" : "0";

        if (isBlank(id)) {
            String key = newRowId();
            String rowId = nextId("LookupCategory", "LookupCategoryId", "LC", "LC%04d");
            jdbc.update("""
                    INSERT INTO dbo.LookupCategory
                    (_id, LookupCategoryId, LookupCategoryName, IsActive, CreatedBy, CreatedDate)
                    VALUES (?, ?, ?, ?, 'Admin', ?)
                    """, key, rowId, name, active, nowIso());
            return;
        }

        requireUpdated(jdbc.update("""
                UPDATE dbo.LookupCategory SET LookupCategoryName = ?, IsActive = ?,
                                              UpdatedBy = 'Admin', UpdatedDate = ?
                WHERE _id = ?
                """, name, active, nowIso(), id), "Lookup category");
    }

    @Transactional
    public void saveLookupItem(String id, CatalogRowDto input) {
        String parent = requireText(input.parent(), "Please select a Lookup category", 200);
        String name = requireText(input.name(), "Please enter Lookup name", 200);
        String code = optionalText(input.code(), 100);
        String config = optionalText(input.config(), 200);
        String threshold = optionalText(input.expenseThreshold(), 100);
        String active = input.active() ? "1" : "0";
        String categoryId = lookup(
                "SELECT TOP 1 LookupCategoryId FROM dbo.LookupCategory WHERE LookupCategoryName = ?",
                parent);

        if (isBlank(id)) {
            String key = newRowId();
            String langData = lookupLangData(null, name, threshold);
            jdbc.update("""
                    INSERT INTO dbo.Lookup
                    (_id, LookupCategoryId, LookupCategoryName, ItemId, en, Prefix, LangData,
                     IsActive, CreatedBy, CreatedDate)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'Admin', ?)
                    """, key, categoryId, parent, code, name, config, langData, active, nowIso());
            return;
        }

        String existingLangData = null;
        try {
            existingLangData = jdbc.query(
                    "SELECT LangData FROM dbo.Lookup WHERE _id = ?",
                    rs -> rs.next() ? rs.getString(1) : null,
                    id);
        } catch (org.springframework.dao.DataAccessException ex) {
            existingLangData = null;
        }
        String langData = lookupLangData(existingLangData, name, threshold);
        requireUpdated(jdbc.update("""
                UPDATE dbo.Lookup SET LookupCategoryId = ?, LookupCategoryName = ?, ItemId = ?,
                                      en = ?, Prefix = ?, LangData = ?, IsActive = ?,
                                      UpdatedBy = 'Admin', UpdatedDate = ?
                WHERE _id = ?
                """, categoryId, parent, code, name, config, langData, active, nowIso(), id),
                "Lookup value");
    }

    /** Update the English name and expense threshold while keeping other LangData keys. */
    private static String lookupLangData(String existing, String name, String threshold) {
        ObjectNode node = JSON.createObjectNode();
        if (existing != null && existing.trim().startsWith("{")) {
            try {
                JsonNode parsed = JSON.readTree(existing);
                if (parsed != null && parsed.isObject()) {
                    node = (ObjectNode) parsed.deepCopy();
                }
            } catch (Exception ignored) {
                // Fall back to a fresh multilingual object.
            }
        }
        node.put("en", name == null ? "" : name);
        node.put("he", threshold == null ? "" : threshold);
        try {
            return JSON.writeValueAsString(node);
        } catch (Exception ex) {
            return "{\"en\":\"\",\"he\":\"\"}";
        }
    }

    /* ------------------------------------------------------------------ */
    /* Modules & features                                                  */
    /* ------------------------------------------------------------------ */

    @Transactional
    public void saveModule(String id, CatalogRowDto input) {
        String name = requireText(input.name(), "Please enter Module Name", 200);
        String active = input.active() ? "1" : "0";
        TenantRef tenant = resolveModuleTenant(id, input);

        if (isBlank(id)) {
            String key = newRowId();
            String rowId = nextId("Module", "ModuleId", "MO", "MO%04d");
            jdbc.update("""
                    INSERT INTO dbo.Module
                    (_id, ModuleId, ModuleName, IsActive, TenantId, TenantName, CreatedBy, CreatedDate)
                    VALUES (?, ?, ?, ?, ?, ?, 'Admin', ?)
                    """, key, rowId, name, active,
                    tenant.tenantId(), tenant.tenantName(), nowIso());
            return;
        }

        requireUpdated(jdbc.update("""
                UPDATE dbo.Module SET ModuleName = ?, IsActive = ?,
                                      TenantId = ?, TenantName = ?,
                                      UpdatedBy = 'Admin', UpdatedDate = ?
                WHERE _id = ?
                """, name, active, tenant.tenantId(), tenant.tenantName(), nowIso(), id), "Module");
    }

    @Transactional
    public void saveFeature(String id, CatalogRowDto input) {
        String parent = requireText(input.parent(), "Please select a Module", 200);
        String name = requireText(input.name(), "Please enter Feature Name", 200);
        String code = optionalText(input.code(), 200);
        if (code.isEmpty()) {
            code = generatedFeatureAlias(name);
        }
        String active = input.active() ? "1" : "0";

        List<ModuleRef> modules = modulesByName(parent, input.tenantId());
        if (modules.isEmpty()) {
            throw new InvalidFilterException("Please select a Module");
        }
        if (modules.size() > 1) {
            throw new InvalidFilterException(
                    "Multiple modules match this name. Select a tenant.");
        }
        ModuleRef module = modules.get(0);
        TenantRef tenant = resolveFeatureTenant(id, module, input);

        if (isBlank(id)) {
            String key = newRowId();
            String rowId = nextId("Feature", "FeatureId", "FT", "FT%04d");
            jdbc.update("""
                    INSERT INTO dbo.Feature
                    (_id, ModuleId, ModuleName, FeatureId, FeatureName, AliasFeatureId, IsActive,
                     TenantId, TenantName, CreatedBy, CreatedDate)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'Admin', ?)
                    """, key, module.moduleId(), parent, rowId, name, code, active,
                    tenant.tenantId(), tenant.tenantName(), nowIso());
            return;
        }

        FeatureTenant existing = loadFeatureTenant(id);
        if (existing != null
                && !isBlank(existing.tenantId())
                && !isBlank(tenant.tenantId())
                && !existing.tenantId().trim().equalsIgnoreCase(tenant.tenantId().trim())) {
            throw new InvalidFilterException(
                    "Moving a feature between tenants is not supported.");
        }

        requireUpdated(jdbc.update("""
                UPDATE dbo.Feature SET ModuleId = ?, ModuleName = ?, FeatureName = ?,
                                       AliasFeatureId = ?, IsActive = ?,
                                       TenantId = ?, TenantName = ?,
                                       UpdatedBy = 'Admin', UpdatedDate = ?
                WHERE _id = ?
                """, module.moduleId(), parent, name, code, active,
                tenant.tenantId(), tenant.tenantName(), nowIso(), id), "Feature");
    }

    /* ------------------------------------------------------------------ */
    /* Roles                                                               */
    /* ------------------------------------------------------------------ */

    @Transactional
    public void saveRole(String id, RoleDto input) {
        String name = requireText(input.name(), "Please enter Role Name", 200);
        String geoLevel = optionalText(input.geoLevel(), 100);
        String active = input.active() ? "1" : "0";
        TenantRef tenant = resolveRoleTenant(id, input);

        if (isBlank(id)) {
            Integer duplicates = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM dbo.Role
                    WHERE LOWER(LTRIM(RTRIM(COALESCE(RoleName, '')))) = LOWER(?)
                    """, Integer.class, name);
            if (duplicates != null && duplicates > 0) {
                throw new InvalidFilterException("A role with this name already exists.");
            }
            String key = newRowId();
            String rowId = nextId("Role", "RoleId", "RL", "RL%06d");
            jdbc.update("""
                    INSERT INTO dbo.Role
                    (_id, RoleId, RoleName, HighestSalesAreaLevelAccessField, IsActive,
                     TenantId, TenantName, CreatedBy, CreatedDate)
                    VALUES (?, ?, ?, ?, ?, ?, ?, 'Admin', ?)
                    """, key, rowId, name, geoLevel, active,
                    tenant.tenantId(), tenant.tenantName(), nowIso());
            return;
        }

        RoleTenant previous = loadRoleTenant(id);
        if (previous == null) {
            throw new InvalidFilterException("Role not found.");
        }
        String previousName = previous.roleName();

        String previousKey = previousName.trim().toLowerCase(Locale.ROOT);
        String nextKey = name.trim().toLowerCase(Locale.ROOT);
        if (!previousKey.equals(nextKey)) {
            Integer duplicates = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM dbo.Role
                    WHERE LOWER(LTRIM(RTRIM(COALESCE(RoleName, '')))) = LOWER(?)
                    """, Integer.class, name);
            if (duplicates != null && duplicates > 0) {
                throw new InvalidFilterException("A role with this name already exists.");
            }
        }

        // Update every duplicate row sharing the previous trimmed name so legacy
        // trailing-space duplicates stay in sync with the canonical role.
        requireUpdated(jdbc.update("""
                UPDATE dbo.Role SET RoleName = ?, HighestSalesAreaLevelAccessField = ?,
                UPDATE dbo.Role SET RoleName = ?, HighestSalesAreaLevelAccessField = ?,
                                    IsActive = ?, TenantId = ?, TenantName = ?,
                                    UpdatedBy = 'Admin', UpdatedDate = ?
                WHERE LOWER(LTRIM(RTRIM(COALESCE(RoleName, '')))) = LOWER(?)
                """, name, geoLevel, active,
                tenant.tenantId(), tenant.tenantName(), nowIso(), previousName), "Role");
        // Keep the denormalised copy on the users in sync when renaming.
        if (!previousKey.equals(nextKey) || !previousName.equals(name)) {
            jdbc.update("""
                    UPDATE dbo.UserDetails SET RoleName = ?
                    WHERE LOWER(LTRIM(RTRIM(COALESCE(RoleName, '')))) = LOWER(?)
                    """, name, previousName);
        }
    }

    /* ------------------------------------------------------------------ */
    /* Users                                                               */
    /* ------------------------------------------------------------------ */

    @Transactional
    public void saveUser(String id, AdminUserInput input) {
        String userName = requireText(input.userName(), "Please enter User Name", 100);
        String firstName = requireText(input.firstName(), "Please enter First Name", 200);
        String lastName = optionalText(input.lastName(), 200);
        String mobile = requireText(input.mobile(), "Please enter Mobile", 30);
        String role = requireText(input.role(), "Please select a Role", 200);
        String version = optionalText(input.version(), 50);
        String greytHR = optionalText(input.greytHR(), 50);
        String doj = storeDate(input.doj());
        String resign = storeDate(input.resignDate());
        String active = input.active() ? "1" : "0";
        String password = optionalText(input.password(), 200);
        String unitName = optionalText(input.unitName(), 200);
        String squadName = optionalText(input.squadName(), 200);
        String territoryName = optionalText(input.territoryName(), 200);
        String fotName = optionalText(input.fotName(), 200);
        boolean geoProvided = input.unitName() != null || input.squadName() != null
                || input.territoryName() != null || input.fotName() != null;
        String roleId = lookup("SELECT TOP 1 RoleId FROM dbo.Role WHERE RoleName = ?", role);

        UserSnapshot previous = isBlank(id) ? null : loadUserSnapshot(id);
        if (!geoProvided && previous != null) {
            unitName = previous.unitName();
            squadName = previous.squadName();
            territoryName = previous.territoryName();
            fotName = previous.fotName();
        }

        String duplicateSql = """
                SELECT COUNT(*) FROM dbo.UserDetails
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?) AND _id <> ?
                """;
        Integer duplicates = jdbc.queryForObject(duplicateSql, Integer.class, userName, id == null ? "" : id);
        if (duplicates != null && duplicates > 0) {
            throw new InvalidFilterException("A user with this user name already exists.");
        }

        if (isBlank(id)) {
            String key = newRowId();
            jdbc.update("""
                    INSERT INTO dbo.UserDetails
                    (_id, UserName, FirstName, LastName, Mobile, Password, RoleId, RoleName,
                     VersionNo, DateOfJoining, DateOfResignOrBreak, GreytHR,
                     L2Name, L3Name, L4Name, L5Name, IsActive,
                     TenantId, TenantName, CreatedBy, CreatedDate)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, '', '', 'Admin', ?)
                    """,
                    key, userName, firstName, lastName, mobile, password == null ? "" : password,
                    roleId, role, version, doj, resign, greytHR,
                    unitName, squadName, territoryName, fotName, active, nowIso());
            String displayName = displayName(firstName, lastName);
            events.publishEvent(new UserChangeEvent(
                    "User added",
                    displayName,
                    userName,
                    List.of(
                            "Name: " + displayName,
                            "Username: " + userName,
                            "Role: " + role,
                            "Status: " + activeLabel(input.active()))));
            return;
        }

        int updated;
        if (password != null) {
            updated = jdbc.update("""
                    UPDATE dbo.UserDetails
                    SET UserName = ?, FirstName = ?, LastName = ?, Mobile = ?, Password = ?,
                        RoleId = ?, RoleName = ?, VersionNo = ?, DateOfJoining = ?,
                        DateOfResignOrBreak = ?, GreytHR = ?,
                        L2Name = ?, L3Name = ?, L4Name = ?, L5Name = ?,
                        IsActive = ?, UpdatedBy = 'Admin', UpdatedDate = ?
                    WHERE _id = ?
                    """,
                    userName, firstName, lastName, mobile, password, roleId, role, version,
                    doj, resign, greytHR,
                    unitName, squadName, territoryName, fotName,
                    active, nowIso(), id);
        } else {
            updated = jdbc.update("""
                    UPDATE dbo.UserDetails
                    SET UserName = ?, FirstName = ?, LastName = ?, Mobile = ?,
                        RoleId = ?, RoleName = ?, VersionNo = ?, DateOfJoining = ?,
                        DateOfResignOrBreak = ?, GreytHR = ?,
                        L2Name = ?, L3Name = ?, L4Name = ?, L5Name = ?,
                        IsActive = ?, UpdatedBy = 'Admin', UpdatedDate = ?
                    WHERE _id = ?
                    """,
                    userName, firstName, lastName, mobile, roleId, role, version,
                    doj, resign, greytHR,
                    unitName, squadName, territoryName, fotName,
                    active, nowIso(), id);
        }
        requireUpdated(updated, "User");

        String displayName = displayName(firstName, lastName);
        List<String> changes = userChanges(
                previous,
                displayName,
                userName,
                mobile,
                role,
                version,
                doj,
                resign,
                greytHR,
                input.active(),
                unitName,
                squadName,
                territoryName,
                fotName);
        String action = "User edited";
        if (previous != null && previous.active() != input.active()) {
            action = input.active() ? "User activated" : "User deactivated";
        }
        if (changes.isEmpty()) {
            changes = List.of("User details saved; no field values changed.");
        }
        events.publishEvent(new UserChangeEvent(action, displayName, userName, changes));
    }

    private UserSnapshot loadUserSnapshot(String id) {
        return jdbc.query("""
                SELECT FirstName, LastName, UserName, Mobile, RoleName, VersionNo,
                       DateOfJoining, DateOfResignOrBreak, GreytHR, IsActive,
                       L2Name, L3Name, L4Name, L5Name
                FROM dbo.UserDetails
                WHERE _id = ?
                """, rs -> rs.next()
                ? new UserSnapshot(
                        rs.getString("FirstName"),
                        rs.getString("LastName"),
                        rs.getString("UserName"),
                        rs.getString("Mobile"),
                        rs.getString("RoleName"),
                        rs.getString("VersionNo"),
                        rs.getString("DateOfJoining"),
                        rs.getString("DateOfResignOrBreak"),
                        rs.getString("GreytHR"),
                        isActiveValue(rs.getString("IsActive")),
                        rs.getString("L2Name"),
                        rs.getString("L3Name"),
                        rs.getString("L4Name"),
                        rs.getString("L5Name"))
                : null, id);
    }

    private List<String> userChanges(
            UserSnapshot previous,
            String displayName,
            String userName,
            String mobile,
            String role,
            String version,
            String doj,
            String resign,
            String greytHR,
            boolean active,
            String unitName,
            String squadName,
            String territoryName,
            String fotName) {
        if (previous == null) {
            List<String> created = new java.util.ArrayList<>(List.of(
                    "Name: " + displayName,
                    "Username: " + userName,
                    "Role: " + role,
                    "Status: " + activeLabel(active)));
            if (!isBlank(unitName)) {
                created.add("Unit: " + unitName);
            }
            if (!isBlank(squadName)) {
                created.add("Squad: " + squadName);
            }
            if (!isBlank(territoryName)) {
                created.add("Territory: " + territoryName);
            }
            if (!isBlank(fotName)) {
                created.add("FOT: " + fotName);
            }
            return List.copyOf(created);
        }

        List<String> changes = new java.util.ArrayList<>();
        addChange(changes, "Name", displayName(previous.firstName(), previous.lastName()), displayName);
        addChange(changes, "Username", previous.userName(), userName);
        addChange(changes, "Mobile", previous.mobile(), mobile);
        addChange(changes, "Role", previous.role(), role);
        addChange(changes, "Version", previous.version(), version);
        addChange(changes, "Date of joining", previous.doj(), doj);
        addChange(changes, "Resign date", previous.resignDate(), resign);
        addChange(changes, "GreytHR", previous.greytHR(), greytHR);
        addChange(changes, "Unit", previous.unitName(), unitName);
        addChange(changes, "Squad", previous.squadName(), squadName);
        addChange(changes, "Territory", previous.territoryName(), territoryName);
        addChange(changes, "FOT", previous.fotName(), fotName);
        if (previous.active() != active) {
            changes.add("Status: " + activeLabel(previous.active())
                    + " → " + activeLabel(active));
        }
        return List.copyOf(changes);
    }

    private static void addChange(List<String> changes, String label, String before, String after) {
        String previous = emptyLabel(before);
        String current = emptyLabel(after);
        if (!previous.equals(current)) {
            changes.add(label + ": " + previous + " → " + current);
        }
    }

    private static String emptyLabel(String value) {
        return value == null || value.isBlank() ? "—" : value.trim();
    }

    private static String displayName(String firstName, String lastName) {
        String first = firstName == null ? "" : firstName.trim();
        String last = lastName == null ? "" : lastName.trim();
        String combined = (first + " " + last).trim();
        return combined.isEmpty() ? "Unnamed user" : combined;
    }

    private static String activeLabel(boolean active) {
        return active ? "Active" : "Inactive";
    }

    private static boolean isActiveValue(String value) {
        if (value == null) {
            return false;
        }
        String normalized = value.trim();
        return "1".equals(normalized)
                || "true".equalsIgnoreCase(normalized)
                || "yes".equalsIgnoreCase(normalized);
    }

    private record UserSnapshot(
            String firstName,
            String lastName,
            String userName,
            String mobile,
            String role,
            String version,
            String doj,
            String resignDate,
            String greytHR,
            boolean active,
            String unitName,
            String squadName,
            String territoryName,
            String fotName) {
    }

    /* ------------------------------------------------------------------ */
    /* Tenant resolution                                                   */
    /* ------------------------------------------------------------------ */

    private TenantRef resolveModuleTenant(String id, CatalogRowDto input) {
        String requested = trim(input.tenantId());
        if (!isBlank(id)) {
            TenantRef current = loadModuleTenant(id);
            if (current == null) {
                throw new InvalidFilterException("Module not found.");
            }
            if (!requested.isEmpty()
                    && !isBlank(current.tenantId())
                    && !requested.equalsIgnoreCase(current.tenantId().trim())) {
                throw new InvalidFilterException(
                        "Moving a module between tenants is not supported.");
            }
            if (!isBlank(current.tenantId())) {
                return current;
            }
            String targetId = requested.isEmpty() ? defaultTenantId() : requested;
            if (targetId.isEmpty()) {
                throw new InvalidFilterException("Select a tenant.");
            }
            return validateTenant(targetId);
        }

        String targetId = requested.isEmpty() ? defaultTenantId() : requested;
        if (targetId.isEmpty()) {
            throw new InvalidFilterException("Select a tenant.");
        }
        return validateTenant(targetId);
    }

    private TenantRef resolveFeatureTenant(String id, ModuleRef module, CatalogRowDto input) {
        String moduleTenantId = trim(module.tenantId());
        String requested = trim(input.tenantId());
        if (!moduleTenantId.isEmpty()
                && !requested.isEmpty()
                && !moduleTenantId.equalsIgnoreCase(requested)) {
            throw new InvalidFilterException(
                    "The selected module does not belong to the selected tenant.");
        }
        String targetId = !moduleTenantId.isEmpty()
                ? moduleTenantId
                : (!requested.isEmpty() ? requested : defaultTenantId());
        if (targetId.isEmpty()) {
            throw new InvalidFilterException("Select a tenant.");
        }
        if (!moduleTenantId.isEmpty() && !isBlank(module.tenantName())) {
            return new TenantRef(moduleTenantId, module.tenantName().trim());
        }
        return validateTenant(targetId);
    }

    private TenantRef resolveRoleTenant(String id, RoleDto input) {
        String requested = trim(input.tenantId());
        if (!isBlank(id)) {
            RoleTenant current = loadRoleTenant(id);
            if (current == null) {
                throw new InvalidFilterException("Role not found.");
            }
            if (!requested.isEmpty()
                    && !isBlank(current.tenantId())
                    && !requested.equalsIgnoreCase(current.tenantId().trim())) {
                throw new InvalidFilterException(
                        "Moving a role between tenants is not supported.");
            }
            if (!isBlank(current.tenantId())) {
                return new TenantRef(current.tenantId().trim(),
                        current.tenantName() == null ? "" : current.tenantName().trim());
            }
            String targetId = requested.isEmpty() ? defaultTenantId() : requested;
            if (targetId.isEmpty()) {
                throw new InvalidFilterException("Select a tenant.");
            }
            return validateTenant(targetId);
        }

        String targetId = requested.isEmpty() ? defaultTenantId() : requested;
        if (targetId.isEmpty()) {
            throw new InvalidFilterException("Select a tenant.");
        }
        return validateTenant(targetId);
    }

    private List<ModuleRef> modulesByName(String moduleName, String tenantId) {
        String requestedTenant = trim(tenantId);
        if (requestedTenant.isEmpty()) {
            return jdbc.query("""
                    SELECT ModuleId, ModuleName, TenantId, TenantName
                    FROM dbo.Module
                    WHERE ModuleName = ?
                    ORDER BY ModuleId
                    """, (rs, rowNum) -> moduleRef(rs), moduleName);
        }
        return jdbc.query("""
                SELECT ModuleId, ModuleName, TenantId, TenantName
                FROM dbo.Module
                WHERE ModuleName = ? AND TenantId = ?
                ORDER BY ModuleId
                """, (rs, rowNum) -> moduleRef(rs), moduleName, requestedTenant);
    }

    private ModuleRef moduleRef(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new ModuleRef(
                rs.getString("ModuleId"),
                rs.getString("ModuleName"),
                rs.getString("TenantId"),
                rs.getString("TenantName"));
    }

    private TenantRef loadModuleTenant(String id) {
        List<TenantRef> rows = jdbc.query("""
                SELECT TenantId, TenantName FROM dbo.Module WHERE _id = ?
                """, (rs, rowNum) -> new TenantRef(
                rs.getString("TenantId"), rs.getString("TenantName")), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private FeatureTenant loadFeatureTenant(String id) {
        List<FeatureTenant> rows = jdbc.query("""
                SELECT TenantId, TenantName FROM dbo.Feature WHERE _id = ?
                """, (rs, rowNum) -> new FeatureTenant(
                rs.getString("TenantId"), rs.getString("TenantName")), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private RoleTenant loadRoleTenant(String id) {
        List<RoleTenant> rows = jdbc.query("""
                SELECT RoleName, TenantId, TenantName FROM dbo.Role WHERE _id = ?
                """, (rs, rowNum) -> new RoleTenant(
                rs.getString("RoleName"),
                rs.getString("TenantId"),
                rs.getString("TenantName")), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private String defaultTenantId() {
        TenantRef used = singleTenant("""
                SELECT TenantId, TenantName FROM dbo.Module
                WHERE TenantId IS NOT NULL AND LTRIM(RTRIM(TenantId)) <> ''
                """);
        if (used != null) {
            return used.tenantId();
        }
        used = singleTenant("""
                SELECT TenantId, TenantName FROM dbo.Role
                WHERE TenantId IS NOT NULL AND LTRIM(RTRIM(TenantId)) <> ''
                """);
        if (used != null) {
            return used.tenantId();
        }
        used = singleTenant("SELECT TenantId, TenantName FROM dbo.Tenants");
        return used == null ? "" : used.tenantId();
    }

    private TenantRef singleTenant(String sql) {
        Map<String, String> byId = new java.util.LinkedHashMap<>();
        jdbc.query(sql, rs -> {
            String id = rs.getString("TenantId");
            if (!isBlank(id)) {
                byId.putIfAbsent(id.trim(), trim(rs.getString("TenantName")));
            }
        });
        return byId.size() == 1
                ? new TenantRef(byId.keySet().iterator().next(),
                        byId.values().iterator().next())
                : null;
    }

    private TenantRef validateTenant(String tenantId) {
        String id = trim(tenantId);
        List<TenantRef> rows = jdbc.query("""
                SELECT TenantId, TenantName FROM dbo.Tenants WHERE TenantId = ?
                """, (rs, rowNum) -> new TenantRef(
                rs.getString("TenantId"), rs.getString("TenantName")), id);
        if (rows.isEmpty()) {
            throw new InvalidFilterException("Tenant not found.");
        }
        return rows.get(0);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private record TenantRef(String tenantId, String tenantName) {
    }

    private record ModuleRef(String moduleId,
                             String moduleName,
                             String tenantId,
                             String tenantName) {
    }

    private record FeatureTenant(String tenantId, String tenantName) {
    }

    private record RoleTenant(String roleName, String tenantId, String tenantName) {
    }

    /* ------------------------------------------------------------------ */
    /* Helpers                                                             */
    /* ------------------------------------------------------------------ */

    /** Admin → Users lock action: only the password column is changed. */
    @Transactional
    public void resetPassword(String id, String password) {
        if (isBlank(id)) {
            throw new InvalidFilterException("A user is required.");
        }
        String value = requireText(password, "Please enter Password", 200);
        int updated = jdbc.update("""
                UPDATE dbo.UserDetails
                SET Password = ?, UpdatedBy = 'Admin', UpdatedDate = ?
                WHERE _id = ?
                """, value, nowIso(), id);
        requireUpdated(updated, "User");
    }

    private static String normaliseLevel(String level) {
        if (level == null || level.isBlank()) {
            throw new InvalidFilterException("A geo level is required.");
        }
        return level.trim().toLowerCase(Locale.ROOT);
    }

    private String lookup(String sql, String value) {
        try {
            String id = jdbc.queryForObject(sql, String.class, value);
            return id == null ? "" : id;
        } catch (org.springframework.dao.DataAccessException ex) {
            return "";
        }
    }

    private String nextId(String table, String column, String prefix, String format) {
        List<String> ids = jdbc.query(
                "SELECT " + column + " FROM dbo." + table,
                (rs, rowNum) -> rs.getString(1));
        int max = 0;
        for (String raw : ids) {
            if (raw == null) {
                continue;
            }
            String value = raw.trim();
            if (!value.startsWith(prefix) || value.length() <= prefix.length()) {
                continue;
            }
            try {
                max = Math.max(max, Integer.parseInt(value.substring(prefix.length())));
            } catch (NumberFormatException ignored) {
                // Legacy non-numeric ids are ignored for allocation.
            }
        }
        return String.format(format, max + 1);
    }

    private static String newRowId() {
        // Unique numeric string with the same shape as the Mongo ObjectId
        // decimals used by the source export (no reliance on the DB sequence).
        String id;
        do {
            id = String.valueOf(System.currentTimeMillis())
                    + String.format("%03d", ThreadLocalRandom.current().nextInt(0, 1000));
        } while (id.length() < 16);
        return id;
    }

    private static String nowIso() {
        return java.time.OffsetDateTime.now().format(NOW_FORMAT);
    }

    /** yyyy-MM-dd (from the date picker) -> IST midnight stored as UTC 18:30. */
    static String storeDate(String isoDay) {
        if (isoDay == null || isoDay.isBlank()) {
            return "";
        }
        String trimmed = isoDay.trim();
        if (!trimmed.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return "";
        }
        LocalDate date = LocalDate.parse(trimmed);
        return date.minusDays(1) + "T18:30:00.000+0000";
    }

    private static String jsonText(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\\", "\\\\").replace("\"", "\\\"");
        return "{\"en\":\"" + escaped + "\"}";
    }

    static String generatedFeatureAlias(String featureName) {
        return featureName == null
                ? ""
                : featureName.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private static String requireText(String value, String message, int maxLength) {
        String trimmed = value == null ? null : value.trim();
        if (trimmed == null || trimmed.isEmpty()) {
            throw new InvalidFilterException(message);
        }
        if (trimmed.length() > maxLength) {
            throw new InvalidFilterException(message + " (too long)");
        }
        return trimmed;
    }

    private static String optionalText(String value, int maxLength) {
        String trimmed = value == null ? null : value.trim();
        if (trimmed == null || trimmed.isEmpty()) {
            return "";
        }
        return trimmed.substring(0, Math.min(trimmed.length(), maxLength));
    }

    private static void requireUpdated(int rows, String label) {
        if (rows == 0) {
            throw new InvalidFilterException(label + " not found.");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /* Kept for symmetry with the DTO records used by the controller. */
    public Map<String, Object> saved() {
        return Map.of("saved", true);
    }
}
