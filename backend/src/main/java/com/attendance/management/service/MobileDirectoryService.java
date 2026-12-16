package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileDirectoryItemDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceAccessContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Read-only mobile dealer/farmer directories.
 *
 * <p>The current user's existing workspace scope is applied to CreatedBy. This
 * reuses the same hierarchy scope as the attendance/reporting APIs and never
 * accepts an employee identifier from the client.</p>
 */
@Service
public class MobileDirectoryService {

    private static final String DEALERS_FEATURE_ID = "FT0033";
    private static final String FARMERS_FEATURE_ID = "FT0034";
    private static final int MAX_PAGE_SIZE = 100;

    private final JdbcTemplate jdbc;
    private final RbacService rbacService;

    public MobileDirectoryService(JdbcTemplate jdbc, RbacService rbacService) {
        this.jdbc = jdbc;
        this.rbacService = rbacService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MobileDirectoryItemDto> dealers(
            String username, String search, int page, int size) {
        requireFeature(username, DEALERS_FEATURE_ID);
        List<MobileDirectoryItemDto> rows = jdbc.query("""
                SELECT _id, DealerId, DealerName, DealerTypeValue, Mobile,
                       L2Name, L3Name, L4Name, L5Name, IsActive, CreatedBy
                FROM dbo.Dealer
                """, (rs, rowNum) -> new MobileDirectoryItemDto(
                rs.getString("_id"),
                rs.getString("DealerId"),
                rs.getString("DealerName"),
                rs.getString("DealerTypeValue"),
                rs.getString("Mobile"),
                rs.getString("L2Name"),
                rs.getString("L3Name"),
                rs.getString("L4Name"),
                rs.getString("L5Name"),
                parseActive(rs.getString("IsActive")),
                rs.getString("CreatedBy")));
        return page(rows, username, search, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<MobileDirectoryItemDto> farmers(
            String username, String search, int page, int size) {
        requireFeature(username, FARMERS_FEATURE_ID);
        List<MobileDirectoryItemDto> rows = jdbc.query("""
                SELECT _id, FarmerId, FarmerName, FarmerType, Mobile,
                       L2Name, L3Name, L4Name, L5Name, IsActive, CreatedBy
                FROM dbo.FarmerRegistration
                """, (rs, rowNum) -> new MobileDirectoryItemDto(
                rs.getString("_id"),
                rs.getString("FarmerId"),
                rs.getString("FarmerName"),
                rs.getString("FarmerType"),
                rs.getString("Mobile"),
                rs.getString("L2Name"),
                rs.getString("L3Name"),
                rs.getString("L4Name"),
                rs.getString("L5Name"),
                parseActive(rs.getString("IsActive")),
                rs.getString("CreatedBy")));
        return page(rows, username, search, page, size);
    }

    private PageResponse<MobileDirectoryItemDto> page(
            List<MobileDirectoryItemDto> rows,
            String username,
            String search,
            int page,
            int size) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        Set<String> visible = access.visibleUserNames().stream()
                .map(value -> value == null ? "" : value.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        String needle = text(search).toLowerCase(Locale.ROOT);

        List<MobileDirectoryItemDto> scoped = rows.stream()
                .filter(row -> access.allEmployees()
                        || visible.contains(text(row.createdBy()).toLowerCase(Locale.ROOT)))
                .filter(row -> needle.isEmpty()
                        || contains(row.name(), needle)
                        || contains(row.code(), needle)
                        || contains(row.mobile(), needle))
                .sorted(Comparator.comparing(
                        row -> text(row.name()).toLowerCase(Locale.ROOT)))
                .toList();

        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        int totalPages = scoped.isEmpty()
                ? 0
                : (int) Math.ceil(scoped.size() / (double) safeSize);
        int from = Math.min(safePage * safeSize, scoped.size());
        int to = Math.min(from + safeSize, scoped.size());
        return new PageResponse<>(
                scoped.subList(from, to),
                safePage,
                safeSize,
                scoped.size(),
                totalPages,
                safePage == 0,
                totalPages == 0 || safePage >= totalPages - 1);
    }

    private void requireFeature(String username, String featureId) {
        EffectivePermissionsDto permissions = rbacService.effectivePermissions(username);
        boolean allowed = permissions.permissions() != null
                && permissions.permissions().stream()
                        .filter(feature -> feature.granted())
                        .anyMatch(feature -> featureId.equalsIgnoreCase(feature.featureId()));
        if (!allowed) {
            throw new ForbiddenException(
                    "The requested mobile directory is not enabled for this account.");
        }
    }

    private static boolean contains(String value, String needle) {
        return text(value).toLowerCase(Locale.ROOT).contains(needle);
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean parseActive(String value) {
        String normalized = text(value);
        return "1".equals(normalized)
                || "true".equalsIgnoreCase(normalized)
                || "yes".equalsIgnoreCase(normalized);
    }
}
