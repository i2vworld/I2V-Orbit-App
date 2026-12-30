package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileGrowersDto;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceAccessContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mobile Growers directory (FT0007).
 *
 * <p>Aggregates growers from dbo.Demos and dbo.SeedDemos with the same grower
 * key, JsonData fallbacks and accumulator semantics as the web Demo summary
 * ({@link DemoService#buildGrowers}) so the rows match "Growers" on the web.
 * Rows are scoped to the caller's tenant (blank/NULL legacy tenant allowed) and
 * to the workspace visibility resolved by the bearer token (all employees for
 * admins, the visible employee set otherwise - the same scope the web demo
 * query applies to CreatedBy).</p>
 */
@Service
public class MobileGrowersService {

    static final String FEATURE_ID = "FT0007";
    static final int MAX_LIMIT = 200;
    private static final Pattern BRAND_NAME_PATTERN =
            Pattern.compile("\"BrandName\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern MOBILE_PATTERN =
            Pattern.compile("\"FarmerMobile\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern VILLAGE_PATTERN =
            Pattern.compile("\"Village\"\\s*:\\s*\"([^\"]*)\"");

    private final JdbcTemplate jdbc;
    private final MobileAccessSupport access;

    public MobileGrowersService(JdbcTemplate jdbc, RbacService rbacService) {
        this.jdbc = jdbc;
        this.access = new MobileAccessSupport(jdbc, rbacService);
    }

    @Transactional(readOnly = true)
    public MobileGrowersDto.GrowerPage growers(String username, String search, int limit) {
        EffectivePermissionsDto permissions = access.requireFeature(username, FEATURE_ID, false);
        MobileAccessSupport.Actor actor = access.loadActor(username);
        String tenantId = MobileAccessSupport.resolveTenantId(permissions, actor);
        WorkspaceAccess workspace = WorkspaceAccessContext.current();
        Set<String> visibleUsers = workspace.allEmployees() ? null : visibleUsers(workspace);

        List<DemoRecord> records = new ArrayList<>();
        if (visibleUsers == null || !visibleUsers.isEmpty()) {
            records.addAll(loadRecords("Demos", "CP", tenantId, visibleUsers));
            records.addAll(loadRecords("SeedDemos", "Seed", tenantId, visibleUsers));
        }

        Map<String, GrowerAccumulator> growers = new LinkedHashMap<>();
        for (DemoRecord row : records) {
            if (row.growerKey() == null) {
                continue;
            }
            GrowerAccumulator acc = growers.computeIfAbsent(
                    row.growerKey(), ignored -> new GrowerAccumulator());
            acc.name = MobileAccessSupport.firstNonBlank(acc.name, row.farmer());
            acc.mobile = MobileAccessSupport.firstNonBlank(acc.mobile, row.mobile());
            acc.village = MobileAccessSupport.firstNonBlank(acc.village, row.village());
            acc.demos++;
            if (row.product() != null && !row.product().isBlank()) {
                acc.brands.add(row.product());
            }
            if (row.crop() != null && !row.crop().isBlank()) {
                acc.crops.add(row.crop());
            }
            if (row.date() != null
                    && (acc.lastDemoDate == null || row.date().compareTo(acc.lastDemoDate) > 0)) {
                acc.lastDemoDate = row.date();
            }
        }

        String needle = MobileAccessSupport.trimToEmpty(search).toLowerCase(Locale.ROOT);
        int safeLimit = Math.min(Math.max(limit, 1), MAX_LIMIT);
        List<MobileGrowersDto.GrowerRow> content = growers.entrySet().stream()
                .map(entry -> entry.getValue().toRow(entry.getKey()))
                .filter(row -> matches(row, needle))
                .sorted(Comparator.comparingLong(MobileGrowersDto.GrowerRow::demoCount).reversed()
                        .thenComparing(MobileGrowersDto.GrowerRow::name,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(MobileGrowersDto.GrowerRow::id,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .limit(safeLimit)
                .toList();
        return new MobileGrowersDto.GrowerPage(content);
    }

    private static Set<String> visibleUsers(WorkspaceAccess workspace) {
        Set<String> visible = new LinkedHashSet<>();
        for (String value : workspace.visibleUserNames()) {
            String normalized = MobileAccessSupport.trimToEmpty(value).toLowerCase(Locale.ROOT);
            if (!normalized.isEmpty()) {
                visible.add(normalized);
            }
        }
        return visible;
    }

    private List<DemoRecord> loadRecords(
            String table, String source, String tenantId, Set<String> visibleUsers) {
        StringBuilder sql = new StringBuilder("""
                SELECT _id, FarmerName, FarmerMobile, FarmerLocalId, CropValue, CreatedDate,
                       L5Name, Village, JsonData, CreatedBy
                FROM dbo.%s
                WHERE (TenantId = ? OR TenantId IS NULL OR LTRIM(RTRIM(TenantId)) = '')
                """.formatted(table));
        List<Object> args = new ArrayList<>();
        args.add(tenantId);
        if (visibleUsers != null) {
            sql.append(" AND LOWER(LTRIM(RTRIM(COALESCE(CreatedBy, '')))) IN (")
                    .append(String.join(", ", Collections.nCopies(visibleUsers.size(), "?")))
                    .append(")");
            args.addAll(visibleUsers);
        }
        return jdbc.query(sql.toString(), (rs, rowNum) -> {
            String json = MobileAccessSupport.text(rs.getString("JsonData"));
            String farmer = MobileAccessSupport.text(rs.getString("FarmerName"));
            String mobile = MobileAccessSupport.firstNonBlank(
                    rs.getString("FarmerMobile"), jsonValue(json, MOBILE_PATTERN));
            String product = jsonValue(json, BRAND_NAME_PATTERN);
            if (product == null || "Select".equalsIgnoreCase(product)) {
                product = "Unbranded";
            }
            String village = MobileAccessSupport.firstNonBlank(
                    rs.getString("Village"), jsonValue(json, VILLAGE_PATTERN),
                    rs.getString("L5Name"));
            String localId = MobileAccessSupport.text(rs.getString("FarmerLocalId"));
            String growerKey = MobileAccessSupport.firstNonBlank(localId, mobile, farmer);
            String createdDate = MobileAccessSupport.text(rs.getString("CreatedDate"));
            String date = createdDate != null && createdDate.length() >= 10
                    ? createdDate.substring(0, 10)
                    : createdDate;
            return new DemoRecord(
                    source, growerKey, farmer, mobile, product,
                    MobileAccessSupport.text(rs.getString("CropValue")), village, date);
        }, args.toArray());
    }

    private static boolean matches(MobileGrowersDto.GrowerRow row, String needle) {
        if (needle.isEmpty()) {
            return true;
        }
        return contains(row.name(), needle)
                || contains(row.mobile(), needle)
                || contains(row.village(), needle)
                || contains(row.crop(), needle)
                || contains(row.brand(), needle);
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static String jsonValue(String json, Pattern pattern) {
        if (json == null) {
            return null;
        }
        Matcher matcher = pattern.matcher(json);
        if (!matcher.find()) {
            return null;
        }
        String value = matcher.group(1).trim();
        return value.isEmpty() ? null : value;
    }

    private record DemoRecord(
            String source,
            String growerKey,
            String farmer,
            String mobile,
            String product,
            String crop,
            String village,
            String date) {
    }

    private static final class GrowerAccumulator {
        private String name;
        private String mobile;
        private String village;
        private long demos;
        private String lastDemoDate;
        private final Set<String> brands = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        private final Set<String> crops = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        private MobileGrowersDto.GrowerRow toRow(String key) {
            return new MobileGrowersDto.GrowerRow(
                    key, name, mobile, village,
                    String.join(", ", crops), String.join(", ", brands),
                    demos, lastDemoDate);
        }
    }
}
