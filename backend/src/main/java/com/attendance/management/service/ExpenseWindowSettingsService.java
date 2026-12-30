package com.attendance.management.service;

import com.attendance.management.dto.ExpenseWindowDto;
import com.attendance.management.exception.InvalidFilterException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Admin-configurable expense add/edit window stored in the existing
 * dbo.LookupCategory and dbo.Lookup tables (no schema change).
 *
 * <p>Category {@code LCGOEXPWIN / GO_ExpenseWindow} with items
 * {@code ADD_WINDOW_DAYS} and {@code EDIT_WINDOW_DAYS}; the integer day count
 * lives in the item's {@code en} value so the existing Admin Lookups panel can
 * edit it.</p>
 */
@Service
public class ExpenseWindowSettingsService {

    public static final String CATEGORY_ID = "LCGOEXPWIN";
    public static final String CATEGORY_NAME = "GO_ExpenseWindow";
    public static final String ADD_WINDOW_ITEM = "ADD_WINDOW_DAYS";
    public static final String EDIT_WINDOW_ITEM = "EDIT_WINDOW_DAYS";
    public static final int DEFAULT_WINDOW_DAYS = 7;
    public static final int MIN_WINDOW_DAYS = 0;
    public static final int MAX_WINDOW_DAYS = 365;

    private static final DateTimeFormatter NOW =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");

    private final JdbcTemplate jdbc;

    public ExpenseWindowSettingsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record WindowSettings(int addWindowDays, int editWindowDays) {
    }

    /** Resolved day counts for a tenant, falling back to the defaults (7 / 7). */
    @Transactional(readOnly = true)
    public WindowSettings windowForTenant(String tenantId) {
        String tenant = trim(tenantId);
        if (tenant.isEmpty()) {
            return new WindowSettings(DEFAULT_WINDOW_DAYS, DEFAULT_WINDOW_DAYS);
        }
        return new WindowSettings(
                readDays(tenant, ADD_WINDOW_ITEM, DEFAULT_WINDOW_DAYS),
                readDays(tenant, EDIT_WINDOW_ITEM, DEFAULT_WINDOW_DAYS));
    }

    @Transactional(readOnly = true)
    public ExpenseWindowDto.Settings adminSettings(String username) {
        TenantRef tenant = resolveTenant(username);
        if (tenant == null) {
            return new ExpenseWindowDto.Settings(DEFAULT_WINDOW_DAYS, DEFAULT_WINDOW_DAYS);
        }
        WindowSettings window = windowForTenant(tenant.tenantId());
        return new ExpenseWindowDto.Settings(window.addWindowDays(), window.editWindowDays());
    }

    @Transactional
    public ExpenseWindowDto.Settings update(String username, ExpenseWindowDto.UpdateRequest request) {
        if (request == null) {
            throw new InvalidFilterException("Expense window settings are required.");
        }
        int addDays = requireDays(request.addWindowDays(), "Add window");
        int editDays = requireDays(request.editWindowDays(), "Edit window");
        TenantRef tenant = resolveTenant(username);
        if (tenant == null) {
            throw new InvalidFilterException("The admin account has no tenant scope.");
        }
        String actor = defaultIfBlank(username, "Admin");
        String now = OffsetDateTime.now().format(NOW);
        upsertCategory(tenant, actor, now);
        upsertItem(tenant, ADD_WINDOW_ITEM, Integer.toString(addDays), actor, now);
        upsertItem(tenant, EDIT_WINDOW_ITEM, Integer.toString(editDays), actor, now);
        return new ExpenseWindowDto.Settings(addDays, editDays);
    }

    private int readDays(String tenantId, String itemId, int fallback) {
        List<String> values = jdbc.query("""
                SELECT en FROM dbo.Lookup
                WHERE TenantId = ? AND LOWER(LookupCategoryId) = LOWER(?)
                  AND LOWER(ItemId) = LOWER(?) AND IsActive = '1'
                ORDER BY _id
                """, (rs, rowNum) -> rs.getString("en"), tenantId, CATEGORY_ID, itemId);
        for (String value : values) {
            int parsed = parseDays(value);
            if (parsed >= 0) {
                return parsed;
            }
        }
        return fallback;
    }

    private void upsertCategory(TenantRef tenant, String actor, String now) {
        int updated = jdbc.update("""
                UPDATE dbo.LookupCategory
                SET LookupCategoryId = ?, LookupCategoryName = ?, IsActive = '1',
                    TenantId = ?, TenantName = ?, UpdatedBy = ?, UpdatedDate = ?
                WHERE TenantId = ? AND LOWER(LookupCategoryId) = LOWER(?)
                """,
                CATEGORY_ID, CATEGORY_NAME, tenant.tenantId(), tenant.tenantName(),
                actor, now, tenant.tenantId(), CATEGORY_ID);
        if (updated > 0) {
            return;
        }
        jdbc.update("""
                INSERT INTO dbo.LookupCategory
                (_id, LookupCategoryId, LookupCategoryName, IsActive,
                 TenantId, TenantName, CreatedBy, CreatedDate)
                VALUES (?, ?, ?, '1', ?, ?, ?, ?)
                """,
                newRowId(), CATEGORY_ID, CATEGORY_NAME,
                tenant.tenantId(), tenant.tenantName(), actor, now);
    }

    private void upsertItem(TenantRef tenant, String itemId, String value, String actor, String now) {
        int updated = jdbc.update("""
                UPDATE dbo.Lookup
                SET LookupCategoryId = ?, LookupCategoryName = ?, ItemId = ?, en = ?, IsActive = '1',
                    TenantId = ?, TenantName = ?, UpdatedBy = ?, UpdatedDate = ?
                WHERE TenantId = ? AND LOWER(LookupCategoryId) = LOWER(?)
                  AND LOWER(ItemId) = LOWER(?)
                """,
                CATEGORY_ID, CATEGORY_NAME, itemId, value,
                tenant.tenantId(), tenant.tenantName(), actor, now,
                tenant.tenantId(), CATEGORY_ID, itemId);
        if (updated > 0) {
            return;
        }
        jdbc.update("""
                INSERT INTO dbo.Lookup
                (_id, LookupCategoryId, LookupCategoryName, ItemId, en, IsActive,
                 TenantId, TenantName, CreatedBy, CreatedDate)
                VALUES (?, ?, ?, ?, ?, '1', ?, ?, ?, ?)
                """,
                newRowId(), CATEGORY_ID, CATEGORY_NAME, itemId, value,
                tenant.tenantId(), tenant.tenantName(), actor, now);
    }

    /* ------------------------------------------------------------------ */
    /* Admin tenant resolution (mirrors AdminWriteService conventions)     */
    /* ------------------------------------------------------------------ */

    private TenantRef resolveTenant(String username) {
        String normalized = trim(username);
        if (!normalized.isEmpty()) {
            List<UserTenantRow> users = jdbc.query("""
                    SELECT RoleId, RoleName, TenantId, TenantName
                    FROM dbo.UserDetails
                    WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                    """, (rs, rowNum) -> new UserTenantRow(
                    trim(rs.getString("RoleId")),
                    trim(rs.getString("RoleName")),
                    trim(rs.getString("TenantId")),
                    trim(rs.getString("TenantName"))), normalized);
            if (!users.isEmpty()) {
                UserTenantRow user = users.get(0);
                TenantRef roleTenant = findRoleTenant(user);
                if (roleTenant != null) {
                    return roleTenant;
                }
                if (!user.tenantId().isEmpty()) {
                    return new TenantRef(user.tenantId(),
                            defaultIfBlank(user.tenantName(), user.tenantId()));
                }
            }
        }
        return defaultTenant();
    }

    private TenantRef findRoleTenant(UserTenantRow user) {
        String sql;
        String value;
        if (!user.roleId().isEmpty()) {
            sql = """
                    SELECT TenantId, TenantName FROM dbo.Role
                    WHERE LOWER(LTRIM(RTRIM(RoleId))) = LOWER(?)
                      AND TenantId IS NOT NULL AND LTRIM(RTRIM(TenantId)) <> ''
                    """;
            value = user.roleId();
        } else if (!user.roleName().isEmpty()) {
            sql = """
                    SELECT TenantId, TenantName FROM dbo.Role
                    WHERE LOWER(LTRIM(RTRIM(RoleName))) = LOWER(?)
                      AND TenantId IS NOT NULL AND LTRIM(RTRIM(TenantId)) <> ''
                    """;
            value = user.roleName();
        } else {
            return null;
        }
        List<TenantRef> rows = jdbc.query(sql, (rs, rowNum) -> new TenantRef(
                trim(rs.getString("TenantId")),
                trim(rs.getString("TenantName"))), value);
        for (TenantRef row : rows) {
            if (!row.tenantId().isEmpty()) {
                return new TenantRef(row.tenantId(),
                        defaultIfBlank(row.tenantName(), row.tenantId()));
            }
        }
        return null;
    }

    private TenantRef defaultTenant() {
        TenantRef used = singleTenant("""
                SELECT TenantId, TenantName FROM dbo.Module
                WHERE TenantId IS NOT NULL AND LTRIM(RTRIM(TenantId)) <> ''
                """);
        if (used != null) {
            return used;
        }
        used = singleTenant("""
                SELECT TenantId, TenantName FROM dbo.Role
                WHERE TenantId IS NOT NULL AND LTRIM(RTRIM(TenantId)) <> ''
                """);
        if (used != null) {
            return used;
        }
        return singleTenant("SELECT TenantId, TenantName FROM dbo.Tenants");
    }

    private TenantRef singleTenant(String sql) {
        Map<String, String> byId = new LinkedHashMap<>();
        jdbc.query(sql, rs -> {
            String id = trim(rs.getString("TenantId"));
            if (!id.isEmpty()) {
                byId.putIfAbsent(id, trim(rs.getString("TenantName")));
            }
        });
        if (byId.size() != 1) {
            return null;
        }
        String id = byId.keySet().iterator().next();
        return new TenantRef(id, defaultIfBlank(byId.get(id), id));
    }

    /* ------------------------------------------------------------------ */
    /* Helpers                                                             */
    /* ------------------------------------------------------------------ */

    private static int requireDays(Integer value, String label) {
        if (value == null) {
            throw new InvalidFilterException(label + " days is required.");
        }
        if (value < MIN_WINDOW_DAYS || value > MAX_WINDOW_DAYS) {
            throw new InvalidFilterException(
                    label + " days must be between 0 and " + MAX_WINDOW_DAYS + ".");
        }
        return value;
    }

    private static int parseDays(String value) {
        String raw = trim(value);
        if (raw.isEmpty()) {
            return -1;
        }
        try {
            int parsed = Integer.parseInt(raw);
            return parsed >= MIN_WINDOW_DAYS && parsed <= MAX_WINDOW_DAYS ? parsed : -1;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private static String newRowId() {
        String id;
        do {
            id = String.valueOf(System.currentTimeMillis())
                    + String.format("%03d", ThreadLocalRandom.current().nextInt(0, 1000));
        } while (id.length() < 16);
        return id;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String defaultIfBlank(String value, String fallback) {
        String normalized = trim(value);
        return normalized.isEmpty() ? fallback : normalized;
    }

    private record TenantRef(String tenantId, String tenantName) {
    }

    private record UserTenantRow(
            String roleId, String roleName, String tenantId, String tenantName) {
    }
}
