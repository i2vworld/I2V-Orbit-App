package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileFeatureCatalogDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.dto.RolePermissionSaveRequest;
import com.attendance.management.dto.RolePermissionsDto;
import com.attendance.management.dto.UserPermissionsAuditDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@JdbcTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:rbac-audit;DB_CLOSE_DELAY=-1;MODE=MSSQLServer;NON_KEYWORDS=ROLE,DATE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:rbac-test-schema.sql"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(RbacService.class)
class RbacServiceTest {

    private static final String TENANT = "TE000001";
    private static final String TENANT_NAME = "TENANT ONE";

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private RbacService service;

    @BeforeEach
    void seed() {
        for (String table : List.of(
                "UserDetails", "UserFeatureMapping", "RoleFeatureMapping",
                "Feature", "Module", "Role", "Tenants")) {
            jdbc.update("DELETE FROM dbo." + table);
        }

        jdbc.update("INSERT INTO dbo.Tenants (_id, TenantId, TenantName) VALUES (?, ?, ?)",
                "T1", TENANT, TENANT_NAME);
        jdbc.update("INSERT INTO dbo.Tenants (_id, TenantId, TenantName) VALUES (?, ?, ?)",
                "T2", "TE000002", "TENANT TWO");

        role("R1", "RL000001", "Field Officer", "1");
        role("R2", "RL000002", "Admin", "1");
        role("R3", "RL000003", "Inactive Role", "0");

        module("M1", "MO0001", "Mobile", "1");
        module("M2", "MO0002", "Admin", "1");

        feature("F1", "FT0001", "ATTENDANCE", "Attendance", "MO0001", "Mobile", "1", TENANT);
        feature("F2", "FT0002", "EXPENSE", "Expense", "MO0001", "Mobile", "1", TENANT);
        feature("F3", "FT0003", "ADMIN", "Admin", "MO0002", "Admin", "1", TENANT);
        feature("F4", "FT0004", "INACTIVE_FEATURE", "Inactive feature", "MO0001", "Mobile", "0", TENANT);
        feature("F5", "FT0005", "OTHER_TENANT", "Other tenant", "MO0001", "Mobile", "1", "TE000002");

        user("U1", "ruser", "Ravi", "User", "RL000001", "Field Officer", null, "1");
        user("U2", "inactiveuser", "Inactive", "User", "RL000003", "Inactive Role", null, "1");
        user("U3", "disableduser", "Disabled", "User", "RL000001", "Field Officer", null, "0");

        mapping("RFM1", "RL000001", "FT0001", "ATTENDANCE", "Attendance", "MO0001", "Mobile", "1");
        mapping("RFM2", "RL000001", "FT0002", "EXPENSE", "Expense", "MO0001", "Mobile", "0");
        mapping("RFM3", "RL000001", "FT0004", "INACTIVE_FEATURE", "Inactive feature",
                "MO0001", "Mobile", "1");
        mapping("RFM4", "RL000002", "FT0003", "ADMIN", "Admin", "MO0002", "Admin", "1");

        // A valid revoke, a valid user grant, and a stale row that must be ignored.
        override("UFM1", "ruser", "FT0001", "ATTENDANCE", "Attendance", "MO0001", "Mobile", "0");
        override("UFM2", "ruser", "FT0003", "ADMIN", "Admin", "MO0002", "Admin", "1");
        override("UFM3", "ruser", "FT0001", "WRONG_ALIAS", "Attendance", "MO0001", "Mobile", "1");
    }

    @Test
    void rolePermissionMatrixReflectsStoredMappingsAndInactiveFeatures() {
        RolePermissionsDto role = service.rolePermissions("RL000001", null, null);

        assertThat(role.roleName()).isEqualTo("Field Officer");
        assertThat(role.tenantId()).isEqualTo(TENANT);
        assertThat(role.grantedCount()).isEqualTo(1);
        assertThat(role.totalFeatures()).isEqualTo(4);
        assertThat(role.activeFeatures()).isEqualTo(3);

        assertThat(role.modules())
                .extracting("moduleId")
                .containsExactly("MO0001", "MO0002");

        var mobile = role.modules().get(0);
        assertThat(mobile.grantedCount()).isEqualTo(1);
        assertThat(mobile.totalFeatures()).isEqualTo(3);
        assertThat(mobile.activeFeatures()).isEqualTo(2);

        RbacFeatureDto inactive = mobile.features().stream()
                .filter(feature -> feature.featureId().equals("FT0004"))
                .findFirst()
                .orElseThrow();
        assertThat(inactive.active()).isFalse();
        assertThat(inactive.granted()).isFalse();
    }

    @Test
    void effectivePermissionsApplyValidUserOverridesAndIgnoreStaleRows() {
        EffectivePermissionsDto effective = service.effectivePermissions("ruser");

        assertThat(effective.roleName()).isEqualTo("Field Officer");
        assertThat(effective.tenantId()).isEqualTo(TENANT);
        assertThat(effective.grantedCount()).isEqualTo(1);
        assertThat(effective.activeFeatures()).isEqualTo(3);
        assertThat(effective.permissions())
                .extracting(RbacFeatureDto::featureId)
                .containsExactly("FT0003");
        assertThat(effective.permissions().get(0).source()).isEqualTo("USER_GRANT");

        UserPermissionsAuditDto audit = service.userPermissions("ruser");
        assertThat(audit.roleGrantedCount()).isEqualTo(1);
        assertThat(audit.effectiveCount()).isEqualTo(1);
        assertThat(audit.roleGrants())
                .extracting(RbacFeatureDto::featureId)
                .containsExactly("FT0001");
        assertThat(audit.overrides()).hasSize(3);
        assertThat(audit.overrides().stream().filter(row -> row.valid()).count()).isEqualTo(2);
        assertThat(audit.overrides().stream()
                .anyMatch(row -> !row.valid()
                        && "Alias does not match the feature catalog.".equals(row.reason())))
                .isTrue();
    }

    @Test
    void mobileCatalogUsesActiveFeaturesOnlyAndMarksEffectiveGrants() {
        MobileFeatureCatalogDto catalog = service.featureCatalog("ruser", null, null);

        assertThat(catalog.roleActive()).isTrue();
        assertThat(catalog.grantedCount()).isEqualTo(1);
        assertThat(catalog.activeFeatures()).isEqualTo(3);
        assertThat(catalog.modules()).extracting("moduleId")
                .containsExactly("MO0001", "MO0002");

        assertThat(catalog.modules().get(0).features())
                .extracting(RbacFeatureDto::featureId)
                .containsExactly("FT0001", "FT0002");
        assertThat(catalog.modules().get(0).features())
                .allMatch(feature -> !feature.granted());
        assertThat(catalog.modules().get(1).features().get(0).featureId()).isEqualTo("FT0003");
        assertThat(catalog.modules().get(1).features().get(0).granted()).isTrue();

        MobileFeatureCatalogDto filtered = service.featureCatalog("ruser", "admin", null);
        assertThat(filtered.modules()).hasSize(1);
        assertThat(filtered.modules().get(0).moduleId()).isEqualTo("MO0002");
    }

    @Test
    void saveRolePermissionsIsTransactionalAndReloadsTheNewGrants() {
        RolePermissionsDto saved = service.saveRolePermissions(
                "RL000001",
                new RolePermissionSaveRequest(List.of("FT0002", "FT0003"), null));

        assertThat(saved.grantedCount()).isEqualTo(2);
        assertThat(saved.activeFeatures()).isEqualTo(3);
        assertThat(saved.modules()).extracting("moduleId")
                .containsExactly("MO0001", "MO0002");
        assertThat(saved.modules().get(0).grantedCount()).isEqualTo(1);
        assertThat(saved.modules().get(1).grantedCount()).isEqualTo(1);

        assertThat(active("FT0001")).isFalse();
        assertThat(active("FT0002")).isTrue();
        assertThat(active("FT0003")).isTrue();
        assertThat(active("FT0004")).isFalse();
        assertThat(count("FT0003")).isEqualTo(1);

        RolePermissionsDto reloaded = service.rolePermissions("RL000001", null, null);
        assertThat(reloaded.grantedCount()).isEqualTo(2);
    }

    @Test
    void moduleScopedSaveOnlyReplacesThatModule() {
        RolePermissionsDto saved = service.saveRolePermissions(
                "RL000001",
                new RolePermissionSaveRequest(List.of("FT0002"), "MO0001"));

        assertThat(saved.grantedCount()).isEqualTo(1);
        assertThat(active("FT0001")).isFalse();
        assertThat(active("FT0002")).isTrue();
        assertThat(active("FT0004")).isFalse();
    }

    @Test
    void inactiveOrUnknownFeaturesCannotBeGranted() {
        assertThatThrownBy(() -> service.saveRolePermissions(
                "RL000001",
                new RolePermissionSaveRequest(List.of("FT0004"), null)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("inactive");

        assertThatThrownBy(() -> service.saveRolePermissions(
                "RL000001",
                new RolePermissionSaveRequest(List.of("FT9999"), null)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("does not belong");

        assertThat(active("FT0001")).isTrue();
        assertThat(active("FT0002")).isFalse();
    }

    @Test
    void inactiveRolesAndMissingRolesAreHandled() {
        assertThatThrownBy(() -> service.saveRolePermissions(
                "RL000003",
                new RolePermissionSaveRequest(List.of("FT0001"), null)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("inactive");

        assertThatThrownBy(() -> service.rolePermissions("RL999999", null, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void inactiveUsersCannotUseMobilePermissionsButAdminAuditCanInspectThem() {
        assertThatThrownBy(() -> service.effectivePermissions("disableduser"))
                .isInstanceOf(InvalidCredentialsException.class);

        UserPermissionsAuditDto audit = service.userPermissions("disableduser");
        assertThat(audit.userActive()).isFalse();
        assertThat(audit.effectiveCount()).isEqualTo(1);
    }

    @Test
    void inactiveRoleProducesNoEffectivePermissions() {
        EffectivePermissionsDto effective = service.effectivePermissions("inactiveuser");

        assertThat(effective.roleName()).isEqualTo("Inactive Role");
        assertThat(effective.grantedCount()).isZero();
        assertThat(effective.permissions()).isEmpty();
    }

    private void role(String id, String roleId, String name, String active) {
        jdbc.update("""
                INSERT INTO dbo.Role
                (_id, RoleId, RoleName, IsActive, TenantId, TenantName,
                 HighestSalesAreaLevelAccessField, CreatedBy, CreatedDate)
                VALUES (?, ?, ?, ?, ?, ?, 'COUNTRY', 'Admin', '2026-01-01T00:00:00.000+0000')
                """, id, roleId, name, active, TENANT, TENANT_NAME);
    }

    private void module(String id, String moduleId, String name, String active) {
        jdbc.update("""
                INSERT INTO dbo.Module
                (_id, ModuleId, ModuleName, IsActive, TenantId, TenantName, CreatedBy, CreatedDate)
                VALUES (?, ?, ?, ?, ?, ?, 'Admin', '2026-01-01T00:00:00.000+0000')
                """, id, moduleId, name, active, TENANT, TENANT_NAME);
    }

    private void feature(String id,
                         String featureId,
                         String alias,
                         String name,
                         String moduleId,
                         String moduleName,
                         String active,
                         String tenantId) {
        String tenantName = TENANT.equals(tenantId) ? TENANT_NAME : "TENANT TWO";
        jdbc.update("""
                INSERT INTO dbo.Feature
                (_id, FeatureId, AliasFeatureId, FeatureName, ModuleId, ModuleName,
                 IsActive, TenantId, TenantName, CreatedBy, CreatedDate)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'Admin', '2026-01-01T00:00:00.000+0000')
                """, id, featureId, alias, name, moduleId, moduleName, active, tenantId, tenantName);
    }

    private void user(String id,
                      String username,
                      String firstName,
                      String lastName,
                      String roleId,
                      String roleName,
                      String tenantId,
                      String active) {
        jdbc.update("""
                INSERT INTO dbo.UserDetails
                (_id, UserName, FirstName, LastName, RoleId, RoleName,
                 TenantId, TenantName, IsActive, IsSuperUser)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, '0')
                """, id, username, firstName, lastName, roleId, roleName,
                tenantId, tenantId == null ? null : TENANT_NAME, active);
    }

    private void mapping(String mappingId,
                         String roleId,
                         String featureId,
                         String alias,
                         String name,
                         String moduleId,
                         String moduleName,
                         String active) {
        jdbc.update("""
                INSERT INTO dbo.RoleFeatureMapping
                (_id, RoleFeatureMappingId, RoleId, TenantId, TenantName, FeatureId,
                 AliasFeatureId, FeatureName, ModuleId, ModuleName, IsActive, Readonly,
                 IsSync, CreatedBy, CreatedDate)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, '0', '0', 'Admin',
                        '2026-01-01T00:00:00.000+0000')
                """, mappingId, "RFM" + mappingId, roleId, TENANT, TENANT_NAME,
                featureId, alias, name, moduleId, moduleName, active);
    }

    private void override(String id,
                          String username,
                          String featureId,
                          String alias,
                          String name,
                          String moduleId,
                          String moduleName,
                          String active) {
        jdbc.update("""
                INSERT INTO dbo.UserFeatureMapping
                (_id, UserFeatureMappingId, UserName, RoleId, RoleName, TenantId, TenantName,
                 FeatureId, AliasFeatureId, FeatureName, ModuleId, ModuleName, IsActive,
                 IsSync, CreatedBy, CreatedDate)
                VALUES (?, ?, ?, 'RL000001', 'Field Officer', ?, ?, ?, ?, ?, ?, ?, ?,
                        '0', 'Admin', '2026-01-01T00:00:00.000+0000')
                """, id, "UFM" + id, username, TENANT, TENANT_NAME, featureId, alias,
                name, moduleId, moduleName, active);
    }

    private boolean active(String featureId) {
        Integer value = jdbc.queryForObject("""
                SELECT COUNT(*) FROM dbo.RoleFeatureMapping
                WHERE RoleId = 'RL000001' AND TenantId = ? AND FeatureId = ? AND IsActive = '1'
                """, Integer.class, TENANT, featureId);
        return value != null && value > 0;
    }

    private int count(String featureId) {
        Integer value = jdbc.queryForObject("""
                SELECT COUNT(*) FROM dbo.RoleFeatureMapping
                WHERE RoleId = 'RL000001' AND TenantId = ? AND FeatureId = ?
                """, Integer.class, TENANT, featureId);
        return value == null ? 0 : value;
    }
}
