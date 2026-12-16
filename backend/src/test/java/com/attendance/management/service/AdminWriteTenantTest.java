package com.attendance.management.service;

import com.attendance.management.dto.CatalogRowDto;
import com.attendance.management.dto.RoleDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@JdbcTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:admin-tenant;DB_CLOSE_DELAY=-1;MODE=MSSQLServer;NON_KEYWORDS=ROLE,DATE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:rbac-test-schema.sql"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AdminWriteTenantTest {

    @Autowired
    private JdbcTemplate jdbc;

    private AdminWriteService service;

    @BeforeEach
    void seed() {
        for (String table : List.of(
                "UserDetails", "UserFeatureMapping", "RoleFeatureMapping",
                "Feature", "Module", "Role", "Tenants")) {
            jdbc.update("DELETE FROM dbo." + table);
        }
        jdbc.update("INSERT INTO dbo.Tenants (_id, TenantId, TenantName) VALUES ('T1', 'TE000001', 'TENANT ONE')");
        jdbc.update("INSERT INTO dbo.Tenants (_id, TenantId, TenantName) VALUES ('T2', 'TE000002', 'TENANT TWO')");
        jdbc.update("""
                INSERT INTO dbo.Module
                (_id, ModuleId, ModuleName, IsActive, TenantId, TenantName, CreatedBy, CreatedDate)
                VALUES ('M1', 'MO0001', 'Mobile', '1', 'TE000001', 'TENANT ONE', 'Admin', '2026-01-01T00:00:00.000+0000')
                """);
        ApplicationEventPublisher publisher = event -> { };
        service = new AdminWriteService(jdbc, publisher);
    }

    @Test
    void creatingAFeatureUsesTheModuleTenant() {
        service.saveFeature(null,
                new CatalogRowDto(null, "Mobile", "Tenant-aware feature", "TENANTAWARE", true));

        Map<String, Object> row = jdbc.queryForMap("""
                SELECT ModuleId, TenantId, TenantName
                FROM dbo.Feature WHERE FeatureName = 'Tenant-aware feature'
                """);
        assertThat(row.get("ModuleId")).isEqualTo("MO0001");
        assertThat(row.get("TenantId")).isEqualTo("TE000001");
        assertThat(row.get("TenantName")).isEqualTo("TENANT ONE");
    }

    @Test
    void creatingAFeatureGeneratesAnAliasWhenTheCodeIsOmitted() {
        service.saveFeature(null,
                new CatalogRowDto(null, "Mobile", "Tenant aware Feature", "", true));

        Map<String, Object> row = jdbc.queryForMap("""
                SELECT FeatureId, AliasFeatureId
                FROM dbo.Feature WHERE FeatureName = 'Tenant aware Feature'
                """);
        assertThat(row.get("FeatureId")).isNotNull();
        assertThat(row.get("AliasFeatureId")).isEqualTo("TENANTAWAREFEATURE");
    }

    @Test
    void creatingAModuleUsesTheSingleActiveTenant() {
        service.saveModule(null,
                new CatalogRowDto(null, null, "Reports", "RPT", true));

        Map<String, Object> row = jdbc.queryForMap("""
                SELECT TenantId, TenantName FROM dbo.Module WHERE ModuleName = 'Reports'
                """);
        assertThat(row.get("TenantId")).isEqualTo("TE000001");
        assertThat(row.get("TenantName")).isEqualTo("TENANT ONE");
    }

    @Test
    void creatingARoleUsesTheSingleActiveTenant() {
        service.saveRole(null,
                new RoleDto(null, null, "Tenant-aware role", "COUNTRY", true, 0));

        Map<String, Object> row = jdbc.queryForMap("""
                SELECT TenantId, TenantName FROM dbo.Role WHERE RoleName = 'Tenant-aware role'
                """);
        assertThat(row.get("TenantId")).isEqualTo("TE000001");
        assertThat(row.get("TenantName")).isEqualTo("TENANT ONE");
    }
}
