package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileActivityCatalogDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.exception.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Read-only mobile activity selection over the existing legacy lookup tables.
 *
 * <p>Categories are the active tenant-owned LookupCategory rows whose names use
 * the GO_ activity namespace. Items are the active Lookup rows in the selected
 * category. The English value is read from Lookup.LangData.en with the legacy
 * en/ItemId columns as fallbacks.</p>
 */
@Service
public class MobileActivityCatalogService {

    private static final String ACTIVITY_FEATURE_ID = "FT0028";

    private final JdbcTemplate jdbc;
    private final RbacService rbacService;

    public MobileActivityCatalogService(JdbcTemplate jdbc, RbacService rbacService) {
        this.jdbc = jdbc;
        this.rbacService = rbacService;
    }

    @Transactional(readOnly = true)
    public List<MobileActivityCatalogDto.Category> categories(String username, String search) {
        EffectivePermissionsDto permissions = requireActivityFeature(username);
        String tenantId = requireTenant(permissions);
        String needle = normalize(search);

        List<CategoryRow> rows = jdbc.query("""
                SELECT c.LookupCategoryId,
                       COALESCE(
                           (SELECT MAX(l.LookupCategoryName)
                            FROM dbo.Lookup l
                            WHERE l.LookupCategoryId = c.LookupCategoryId
                              AND l.TenantId = c.TenantId
                              AND l.LookupCategoryName LIKE 'GO[_]%'
                              AND LEN(l.LookupCategoryName) > LEN(c.LookupCategoryName)),
                           c.LookupCategoryName
                       ) AS LookupCategoryName
                FROM dbo.LookupCategory c
                WHERE c.TenantId = ? AND c.IsActive = '1'
                ORDER BY c.LookupCategoryId
                """, (rs, rowNum) -> new CategoryRow(
                text(rs.getString("LookupCategoryId")),
                text(rs.getString("LookupCategoryName"))), tenantId);

        return rows.stream()
                .filter(row -> !ExpenseWindowSettingsService.CATEGORY_ID.equalsIgnoreCase(row.code()))
                .filter(row -> ActivityCatalogNames.isActivityCategory(row.rawName()))
                .map(row -> new MobileActivityCatalogDto.Category(
                        row.code(),
                        row.code(),
                        ActivityCatalogNames.displayCategoryName(row.rawName()),
                        true,
                        ActivityCatalogNames.displayOrder(row.code())))
                .filter(row -> needle.isEmpty() || row.name().toLowerCase(Locale.ROOT).contains(needle))
                .sorted((left, right) -> Integer.compare(left.displayOrder(), right.displayOrder()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MobileActivityCatalogDto.Item> items(
            String username, String categoryId, String search) {
        EffectivePermissionsDto permissions = requireActivityFeature(username);
        String tenantId = requireTenant(permissions);
        String normalizedCategory = trimToEmpty(categoryId);
        if (normalizedCategory.isEmpty()) {
            throw new InvalidFilterException("Activity category is required.");
        }
        CategoryRow category = findCategory(tenantId, normalizedCategory);
        if (category == null) {
            throw new ResourceNotFoundException("Activity category not found.");
        }
        if (!ActivityCatalogNames.isActivityCategory(category.rawName())) {
            throw new ResourceNotFoundException("Activity category not found.");
        }
        String needle = normalize(search);

        List<MobileActivityCatalogDto.Item> rows = jdbc.query("""
                SELECT l.ItemId,
                       COALESCE(
                           NULLIF(LTRIM(RTRIM(JSON_VALUE(l.LangData, '$.en'))), ''),
                           NULLIF(LTRIM(RTRIM(l.en)), ''),
                           l.ItemId
                       ) AS ItemName
                FROM dbo.Lookup l
                WHERE l.TenantId = ? AND l.LookupCategoryId = ? AND l.IsActive = '1'
                ORDER BY TRY_CONVERT(int, REPLACE(l.ItemId, 'LKP', '')), l.ItemId
                """, (rs, rowNum) -> {
                    String code = text(rs.getString("ItemId"));
                    return new MobileActivityCatalogDto.Item(
                            category.code(),
                            category.code(),
                            code,
                            code,
                            text(rs.getString("ItemName")),
                            true,
                            ActivityCatalogNames.displayOrder(code));
                }, tenantId, category.code());

        return rows.stream()
                .filter(row -> needle.isEmpty() || row.name().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    @Transactional(readOnly = true)
    public MobileActivityCatalogDto.Selection resolveSelection(
            String tenantId, String categoryId, String itemId) {
        String normalizedCategory = trimToEmpty(categoryId);
        String normalizedItem = trimToEmpty(itemId);
        if (normalizedCategory.isEmpty() || normalizedItem.isEmpty()) {
            throw new InvalidFilterException("Activity category and item are required.");
        }
        CategoryRow category = findCategory(tenantId, normalizedCategory);
        if (category == null || !ActivityCatalogNames.isActivityCategory(category.rawName())) {
            throw new InvalidFilterException("Selected activity is not available.");
        }
        List<MobileActivityCatalogDto.Selection> rows = jdbc.query("""
                SELECT l.ItemId,
                       COALESCE(
                           NULLIF(LTRIM(RTRIM(JSON_VALUE(l.LangData, '$.en'))), ''),
                           NULLIF(LTRIM(RTRIM(l.en)), ''),
                           l.ItemId
                       ) AS ItemName
                FROM dbo.Lookup l
                WHERE l.TenantId = ? AND l.LookupCategoryId = ?
                  AND l.ItemId = ? AND l.IsActive = '1'
                """, (rs, rowNum) -> new MobileActivityCatalogDto.Selection(
                        category.code(),
                        ActivityCatalogNames.displayCategoryName(category.rawName()),
                        text(rs.getString("ItemId")),
                        text(rs.getString("ItemName"))),
                tenantId, category.code(), normalizedItem);
        if (rows.isEmpty()) {
            throw new InvalidFilterException("Selected activity is not available.");
        }
        return rows.get(0);
    }

    private CategoryRow findCategory(String tenantId, String categoryId) {
        if (ExpenseWindowSettingsService.CATEGORY_ID.equalsIgnoreCase(trimToEmpty(categoryId))) {
            return null;
        }
        List<CategoryRow> rows = jdbc.query("""
                SELECT c.LookupCategoryId,
                       COALESCE(
                           (SELECT MAX(l.LookupCategoryName)
                            FROM dbo.Lookup l
                            WHERE l.LookupCategoryId = c.LookupCategoryId
                              AND l.TenantId = c.TenantId
                              AND l.LookupCategoryName LIKE 'GO[_]%'
                              AND LEN(l.LookupCategoryName) > LEN(c.LookupCategoryName)),
                           c.LookupCategoryName
                       ) AS LookupCategoryName
                FROM dbo.LookupCategory c
                WHERE c.TenantId = ? AND c.IsActive = '1'
                  AND LOWER(c.LookupCategoryId) = LOWER(?)
                """, (rs, rowNum) -> new CategoryRow(
                text(rs.getString("LookupCategoryId")),
                text(rs.getString("LookupCategoryName"))), tenantId, categoryId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private EffectivePermissionsDto requireActivityFeature(String username) {
        String normalized = trimToEmpty(username);
        if (normalized.isEmpty()) {
            throw new InvalidCredentialsException();
        }
        EffectivePermissionsDto permissions = rbacService.effectivePermissions(normalized);
        if (!permissions.active()) {
            throw new InvalidCredentialsException();
        }
        RbacFeatureDto grant = permissions.permissions() == null ? null
                : permissions.permissions().stream()
                        .filter(feature -> feature.granted()
                                && ACTIVITY_FEATURE_ID.equalsIgnoreCase(feature.featureId()))
                        .findFirst()
                        .orElse(null);
        if (grant == null) {
            throw new ForbiddenException("The Add Activity feature is not enabled for this account.");
        }
        return permissions;
    }

    private static String requireTenant(EffectivePermissionsDto permissions) {
        String tenantId = trimToEmpty(permissions.tenantId());
        if (tenantId.isEmpty()) {
            throw new ForbiddenException("The account has no tenant scope.");
        }
        return tenantId;
    }

    private static String normalize(String value) {
        return trimToEmpty(value).toLowerCase(Locale.ROOT);
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static String text(String value) {
        String trimmed = trimToEmpty(value);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record CategoryRow(String code, String rawName) {
    }
}