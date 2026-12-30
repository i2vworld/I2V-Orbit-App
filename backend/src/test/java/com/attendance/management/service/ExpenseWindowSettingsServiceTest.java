package com.attendance.management.service;

import com.attendance.management.dto.ExpenseWindowDto;
import com.attendance.management.exception.InvalidFilterException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@JdbcTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:expense-window;DB_CLOSE_DELAY=-1;MODE=MSSQLServer;NON_KEYWORDS=YEAR,MONTH,DATE,ROLE,VALUE,KEY",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:expense-test-schema.sql"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(ExpenseWindowSettingsService.class)
class ExpenseWindowSettingsServiceTest {

    private static final String TENANT = "TE000001";
    private static final String TENANT_NAME = "TENANT ONE";

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ExpenseWindowSettingsService service;

    @BeforeEach
    void seed() {
        for (String table : List.of(
                "Lookup", "LookupCategory", "UserDetails", "Role", "Module", "Tenants")) {
            jdbc.update("DELETE FROM dbo." + table);
        }
        jdbc.update("INSERT INTO dbo.Tenants (_id, TenantId, TenantName) VALUES ('T1', ?, ?)",
                TENANT, TENANT_NAME);
        jdbc.update("INSERT INTO dbo.Tenants (_id, TenantId, TenantName) VALUES ('T2', 'TE000002', 'TENANT TWO')");
        jdbc.update("""
                INSERT INTO dbo.UserDetails
                (_id, UserName, FirstName, LastName, RoleId, RoleName, TenantId, TenantName, IsActive)
                VALUES ('U1', 'admin', 'Admin', 'User', 'RL000001', 'Admin', ?, ?, '1')
                """, TENANT, TENANT_NAME);
    }

    @Test
    void adminSettingsReturnDefaultsWhenNoConfigExists() {
        ExpenseWindowDto.Settings settings = service.adminSettings("admin");

        assertThat(settings.addWindowDays()).isEqualTo(7);
        assertThat(settings.editWindowDays()).isEqualTo(7);
        assertThat(service.windowForTenant(TENANT).addWindowDays()).isEqualTo(7);
        assertThat(service.windowForTenant(TENANT).editWindowDays()).isEqualTo(7);
    }

    @Test
    void adminPutUpsertsCategoryAndItemsInAdminTenant() {
        ExpenseWindowDto.Settings saved = service.update("admin",
                new ExpenseWindowDto.UpdateRequest(10, 4));

        assertThat(saved.addWindowDays()).isEqualTo(10);
        assertThat(saved.editWindowDays()).isEqualTo(4);

        List<Map<String, Object>> categories = jdbc.queryForList(
                "SELECT * FROM dbo.LookupCategory WHERE LookupCategoryId = 'LCGOEXPWIN'");
        assertThat(categories).hasSize(1);
        Map<String, Object> category = categories.get(0);
        assertThat(category.get("LookupCategoryName")).isEqualTo("GO_ExpenseWindow");
        assertThat(category.get("IsActive")).isEqualTo("1");
        assertThat(category.get("TenantId")).isEqualTo(TENANT);
        assertThat(category.get("TenantName")).isEqualTo(TENANT_NAME);
        assertThat(category.get("CreatedBy")).isEqualTo("admin");
        assertThat(category.get("CreatedDate")).isNotNull();

        List<Map<String, Object>> items = jdbc.queryForList("""
                SELECT ItemId, en, LookupCategoryId, LookupCategoryName, IsActive,
                       TenantId, TenantName, CreatedBy
                FROM dbo.Lookup
                WHERE LookupCategoryId = 'LCGOEXPWIN'
                ORDER BY ItemId
                """);
        assertThat(items).hasSize(2);
        Map<String, Object> addItem = items.get(0);
        assertThat(addItem.get("ItemId")).isEqualTo("ADD_WINDOW_DAYS");
        assertThat(addItem.get("en")).isEqualTo("10");
        assertThat(addItem.get("LookupCategoryName")).isEqualTo("GO_ExpenseWindow");
        assertThat(addItem.get("IsActive")).isEqualTo("1");
        assertThat(addItem.get("TenantId")).isEqualTo(TENANT);
        assertThat(addItem.get("TenantName")).isEqualTo(TENANT_NAME);
        assertThat(items.get(1).get("ItemId")).isEqualTo("EDIT_WINDOW_DAYS");
        assertThat(items.get(1).get("en")).isEqualTo("4");

        ExpenseWindowDto.Settings second = service.update("admin",
                new ExpenseWindowDto.UpdateRequest(0, 365));
        assertThat(second.addWindowDays()).isZero();
        assertThat(second.editWindowDays()).isEqualTo(365);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM dbo.LookupCategory WHERE LookupCategoryId = 'LCGOEXPWIN'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM dbo.Lookup WHERE LookupCategoryId = 'LCGOEXPWIN'",
                Integer.class)).isEqualTo(2);
        Map<String, Object> updated = jdbc.queryForMap(
                "SELECT en, UpdatedBy, UpdatedDate FROM dbo.Lookup WHERE ItemId = 'ADD_WINDOW_DAYS'");
        assertThat(updated.get("en")).isEqualTo("0");
        assertThat(updated.get("UpdatedBy")).isEqualTo("admin");
        assertThat(updated.get("UpdatedDate")).isNotNull();

        ExpenseWindowDto.Settings readBack = service.adminSettings("admin");
        assertThat(readBack.addWindowDays()).isZero();
        assertThat(readBack.editWindowDays()).isEqualTo(365);
    }

    @Test
    void windowForTenantReadsActiveValuesAndFallsBackOnInvalidOrInactive() {
        insertLookup("L1", "ADD_WINDOW_DAYS", "9", "1", TENANT);
        insertLookup("L2", "EDIT_WINDOW_DAYS", "5", "1", TENANT);

        ExpenseWindowSettingsService.WindowSettings window = service.windowForTenant(TENANT);
        assertThat(window.addWindowDays()).isEqualTo(9);
        assertThat(window.editWindowDays()).isEqualTo(5);

        jdbc.update("UPDATE dbo.Lookup SET IsActive = '0' WHERE _id = 'L2'");
        assertThat(service.windowForTenant(TENANT).editWindowDays()).isEqualTo(7);

        jdbc.update("UPDATE dbo.Lookup SET IsActive = '1', en = 'abc' WHERE _id = 'L1'");
        assertThat(service.windowForTenant(TENANT).addWindowDays()).isEqualTo(7);

        jdbc.update("UPDATE dbo.Lookup SET en = '400' WHERE _id = 'L1'");
        assertThat(service.windowForTenant(TENANT).addWindowDays()).isEqualTo(7);

        assertThat(service.windowForTenant("  ").addWindowDays()).isEqualTo(7);
        assertThat(service.windowForTenant("TE999999").editWindowDays()).isEqualTo(7);

        // Other tenant values never leak across tenants.
        insertLookup("L3", "ADD_WINDOW_DAYS", "12", "1", "TE000002");
        assertThat(service.windowForTenant(TENANT).addWindowDays()).isEqualTo(7);
        assertThat(service.windowForTenant("TE000002").addWindowDays()).isEqualTo(12);
    }

    @Test
    void updateValidatesRequiredValuesAndRanges() {
        assertThatThrownBy(() -> service.update("admin", null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("required");
        assertThatThrownBy(() -> service.update("admin",
                new ExpenseWindowDto.UpdateRequest(null, 7)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("Add window days");
        assertThatThrownBy(() -> service.update("admin",
                new ExpenseWindowDto.UpdateRequest(7, null)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("Edit window days");
        assertThatThrownBy(() -> service.update("admin",
                new ExpenseWindowDto.UpdateRequest(7, 366)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("between 0 and 365");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM dbo.LookupCategory", Integer.class))
                .isZero();
    }

    @Test
    void tenantFallsBackToRoleThenSingleTenant() {
        // User has no tenant; role carries TENANT TWO.
        jdbc.update("DELETE FROM dbo.UserDetails");
        jdbc.update("""
                INSERT INTO dbo.Role (_id, RoleId, RoleName, IsActive, TenantId, TenantName)
                VALUES ('R2', 'RL000002', 'Admin', '1', 'TE000002', 'TENANT TWO')
                """);
        jdbc.update("""
                INSERT INTO dbo.UserDetails
                (_id, UserName, FirstName, LastName, RoleId, RoleName, TenantId, TenantName, IsActive)
                VALUES ('U2', 'admin2', 'Admin', 'Two', 'RL000002', 'Admin', '', '', '1')
                """);

        service.update("admin2", new ExpenseWindowDto.UpdateRequest(3, 2));

        Map<String, Object> row = jdbc.queryForMap("""
                SELECT TenantId, TenantName FROM dbo.LookupCategory WHERE LookupCategoryId = 'LCGOEXPWIN'
                """);
        assertThat(row.get("TenantId")).isEqualTo("TE000002");
        assertThat(row.get("TenantName")).isEqualTo("TENANT TWO");

        // Unknown admin falls back to the single configured tenant.
        jdbc.update("DELETE FROM dbo.Tenants WHERE _id = 'T2'");
        jdbc.update("DELETE FROM dbo.Lookup WHERE TenantId = 'TE000002'");
        jdbc.update("DELETE FROM dbo.LookupCategory WHERE TenantId = 'TE000002'");
        ExpenseWindowDto.Settings saved = service.update("ghost",
                new ExpenseWindowDto.UpdateRequest(6, 3));
        assertThat(saved.addWindowDays()).isEqualTo(6);
        assertThat(service.adminSettings("ghost").editWindowDays()).isEqualTo(3);
    }

    private void insertLookup(String id, String itemId, String en, String active, String tenant) {
        jdbc.update("""
                INSERT INTO dbo.Lookup
                (_id, LookupCategoryId, LookupCategoryName, ItemId, en, IsActive, TenantId, TenantName)
                VALUES (?, 'LCGOEXPWIN', 'GO_ExpenseWindow', ?, ?, ?, ?, 'TENANT')
                """, id, itemId, en, active, tenant);
    }
}
