package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileActivityHistoryDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.ResourceNotFoundException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Current-user activity history (FT0028) over dbo.GeneralActivities.
 *
 * <p>Mobile-submitted activities store the farmer, crop, brand, village,
 * count and remarks in the flat text columns; legacy app rows leave those
 * flat columns blank and keep the values in JsonData. Flat values win and
 * JsonData is only parsed as a fallback. Photos are detected from
 * GeneralActivityPhoto1..5 and expense linkage from dbo.Expense.ActivityLocalId
 * = GeneralLocalId.</p>
 */
@Service
public class MobileActivityHistoryService {

    static final String FEATURE_ID = "FT0028";
    static final int MAX_LIMIT = 200;
    private static final Pattern ISO_DATE_PREFIX = Pattern.compile("^(\\d{4}-\\d{2}-\\d{2}).*");
    private static final Pattern LEGACY_DATE = Pattern.compile("^(\\d{2})-(\\d{2})-(\\d{4})$");
    private static final DateTimeFormatter LEGACY_TEXT_DATE =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter API_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final String BASE_SELECT = """
            SELECT g._id, g.GeneralLocalId, g.Activity, g.ActivityValue,
                   g.GeneralActivity, g.GeneralActivityValue,
                   g.GeneralActivityFarmerName, g.GeneralActivityFarmerMobile,
                   g.CropValue, g.BrandValue, g.GeneralActivityVillage,
                   g.GeneralActivityFarmersCount, g.GeneralActivityRemarks, g.Status,
                   g.DateOfGeneralActivity, g.CreatedDate,
                   g.GeneralActivityPhoto1, g.GeneralActivityPhoto2, g.GeneralActivityPhoto3,
                   g.GeneralActivityPhoto4, g.GeneralActivityPhoto5,
                   g.L5Value, g.L5Name, g.JsonData, g.CreatedBy, g.TenantId,
                   CASE WHEN EXISTS (SELECT 1 FROM dbo.Expense e
                                     WHERE e.ActivityLocalId = g.GeneralLocalId
                                       AND e.TenantId = g.TenantId)
                        THEN 1 ELSE 0 END AS ExpenseLinked
            FROM dbo.GeneralActivities g
            """;

    private final JdbcTemplate jdbc;
    private final MobileAccessSupport access;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public MobileActivityHistoryService(JdbcTemplate jdbc, RbacService rbacService) {
        this.jdbc = jdbc;
        this.access = new MobileAccessSupport(jdbc, rbacService);
    }

    @Transactional(readOnly = true)
    public MobileActivityHistoryDto.ActivityHistoryPage activities(
            String username, String search, int limit) {
        EffectivePermissionsDto permissions = access.requireFeature(username, FEATURE_ID, false);
        MobileAccessSupport.Actor actor = access.loadActor(username);
        String tenantId = MobileAccessSupport.resolveTenantId(permissions, actor);
        String needle = MobileAccessSupport.trimToEmpty(search).toLowerCase(Locale.ROOT);
        int safeLimit = Math.min(Math.max(limit, 1), MAX_LIMIT);
        List<ResolvedActivity> rows = jdbc.query(BASE_SELECT + """
                WHERE LOWER(LTRIM(RTRIM(COALESCE(g.CreatedBy, '')))) = LOWER(?)
                  AND g.TenantId = ?
                ORDER BY g.CreatedDate DESC, g._id DESC
                """, (rs, rowNum) -> resolve(rs), actor.username(), tenantId);
        List<MobileActivityHistoryDto.ActivityHistoryRow> content = new ArrayList<>();
        for (ResolvedActivity row : rows) {
            if (!matches(row, needle)) {
                continue;
            }
            content.add(row.toDto());
            if (content.size() >= safeLimit) {
                break;
            }
        }
        return new MobileActivityHistoryDto.ActivityHistoryPage(content);
    }

    @Transactional(readOnly = true)
    public MobileActivityHistoryDto.ActivityHistoryRow activity(String username, String id) {
        EffectivePermissionsDto permissions = access.requireFeature(username, FEATURE_ID, false);
        MobileAccessSupport.Actor actor = access.loadActor(username);
        String tenantId = MobileAccessSupport.resolveTenantId(permissions, actor);
        List<ResolvedActivity> rows = jdbc.query(
                BASE_SELECT + " WHERE g._id = ?",
                (rs, rowNum) -> resolve(rs), MobileAccessSupport.trimToEmpty(id));
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Activity not found.");
        }
        ResolvedActivity row = rows.get(0);
        if (!tenantId.equalsIgnoreCase(MobileAccessSupport.trimToEmpty(row.tenantId()))) {
            throw new ResourceNotFoundException("Activity not found.");
        }
        if (!MobileAccessSupport.sameUser(actor.username(), row.createdBy())) {
            throw new ForbiddenException("You do not have access to this activity.");
        }
        return row.toDto();
    }

    private ResolvedActivity resolve(ResultSet rs) throws SQLException {
        JsonNode json = jsonObject(MobileAccessSupport.text(rs.getString("JsonData")));

        String localId = MobileAccessSupport.firstNonBlank(
                rs.getString("GeneralLocalId"), jsonScalar(json, "GeneralLocalId"));
        String categoryName = MobileAccessSupport.firstNonBlank(
                rs.getString("ActivityValue"), jsonScalar(json, "ActivityValue"),
                rs.getString("Activity"), jsonScalar(json, "Activity"));
        String activityName = MobileAccessSupport.firstNonBlank(
                rs.getString("GeneralActivityValue"), jsonScalar(json, "GeneralActivityValue"),
                rs.getString("GeneralActivity"), jsonScalar(json, "GeneralActivity"));
        String farmerName = MobileAccessSupport.firstNonBlank(
                rs.getString("GeneralActivityFarmerName"),
                jsonScalar(json, "GeneralActivityFarmerName"));
        String farmerMobile = MobileAccessSupport.firstNonBlank(
                rs.getString("GeneralActivityFarmerMobile"),
                jsonScalar(json, "GeneralActivityFarmerMobile"));
        String crop = MobileAccessSupport.firstNonBlank(
                displayList(rs.getString("CropValue")), jsonText(json, "CropValue"));
        String brand = MobileAccessSupport.firstNonBlank(
                displayList(rs.getString("BrandValue")), jsonText(json, "BrandValue"));
        String village = MobileAccessSupport.firstNonBlank(
                rs.getString("GeneralActivityVillage"), jsonScalar(json, "GeneralActivityVillage"),
                jsonScalar(json, "L5Value"), rs.getString("L5Value"), rs.getString("L5Name"));
        Integer farmersCount = parseCount(MobileAccessSupport.firstNonBlank(
                rs.getString("GeneralActivityFarmersCount"),
                jsonScalar(json, "GeneralActivityFarmersCount")));
        String remarks = MobileAccessSupport.firstNonBlank(
                rs.getString("GeneralActivityRemarks"),
                jsonScalar(json, "GeneralActivityRemarks"));
        String status = MobileAccessSupport.text(rs.getString("Status"));
        String activityDate = normalizeDate(MobileAccessSupport.firstNonBlank(
                rs.getString("DateOfGeneralActivity"),
                jsonScalar(json, "DateOfGeneralActivity")));
        String createdAt = MobileAccessSupport.firstNonBlank(
                rs.getString("CreatedDate"), jsonScalar(json, "LocalCreatedDate"));
        boolean hasPhotos = MobileAccessSupport.text(rs.getString("GeneralActivityPhoto1")) != null
                || MobileAccessSupport.text(rs.getString("GeneralActivityPhoto2")) != null
                || MobileAccessSupport.text(rs.getString("GeneralActivityPhoto3")) != null
                || MobileAccessSupport.text(rs.getString("GeneralActivityPhoto4")) != null
                || MobileAccessSupport.text(rs.getString("GeneralActivityPhoto5")) != null;
        boolean expenseLinked = rs.getInt("ExpenseLinked") == 1;

        return new ResolvedActivity(
                MobileAccessSupport.text(rs.getString("_id")),
                localId,
                categoryName,
                activityName,
                farmerName,
                farmerMobile,
                crop,
                brand,
                village,
                farmersCount,
                remarks,
                status,
                activityDate,
                createdAt,
                hasPhotos,
                expenseLinked,
                MobileAccessSupport.text(rs.getString("CreatedBy")),
                MobileAccessSupport.text(rs.getString("TenantId")));
    }

    private JsonNode jsonObject(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(raw);
            return node != null && node.isObject() ? node : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String jsonScalar(JsonNode node, String field) {
        if (node == null) {
            return null;
        }
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.isMissingNode() || value.isContainerNode()) {
            return null;
        }
        return MobileAccessSupport.text(value.asText());
    }

    private static String jsonText(JsonNode node, String field) {
        if (node == null) {
            return null;
        }
        return nodeText(node.get(field));
    }

    private static String nodeText(JsonNode value) {
        if (value == null || value.isNull() || value.isMissingNode()) {
            return null;
        }
        if (value.isArray()) {
            List<String> parts = new ArrayList<>();
            for (JsonNode element : value) {
                String part = nodeText(element);
                if (part != null && !parts.contains(part)) {
                    parts.add(part);
                }
            }
            return parts.isEmpty() ? null : String.join(", ", parts);
        }
        if (value.isObject()) {
            String english = jsonScalar(value, "en");
            return english != null ? english : jsonScalar(value, "value");
        }
        return MobileAccessSupport.text(value.asText());
    }

    private String displayList(String raw) {
        String value = MobileAccessSupport.text(raw);
        if (value == null) {
            return null;
        }
        if (value.startsWith("[") || value.startsWith("{")) {
            try {
                return nodeText(objectMapper.readTree(value));
            } catch (Exception ignored) {
                return value;
            }
        }
        return value;
    }

    private static Integer parseCount(String value) {
        String normalized = MobileAccessSupport.text(value);
        if (normalized == null) {
            return null;
        }
        try {
            return Integer.valueOf(normalized);
        } catch (NumberFormatException ignored) {
            // Fall through to decimal text such as "12.0".
        }
        try {
            BigDecimal decimal = new BigDecimal(normalized);
            return decimal.stripTrailingZeros().scale() <= 0 ? decimal.intValueExact() : null;
        } catch (NumberFormatException | ArithmeticException ex) {
            return null;
        }
    }

    private static String normalizeDate(String value) {
        String raw = MobileAccessSupport.text(value);
        if (raw == null) {
            return null;
        }
        Matcher iso = ISO_DATE_PREFIX.matcher(raw);
        if (iso.matches()) {
            try {
                return LocalDate.parse(iso.group(1), API_DATE).format(API_DATE);
            } catch (DateTimeParseException ignored) {
                // Fall through to the remaining formats.
            }
        }
        Matcher legacy = LEGACY_DATE.matcher(raw);
        if (legacy.matches()) {
            try {
                return LocalDate.of(
                        Integer.parseInt(legacy.group(3)),
                        Integer.parseInt(legacy.group(2)),
                        Integer.parseInt(legacy.group(1))).format(API_DATE);
            } catch (RuntimeException ignored) {
                // Fall through to the remaining formats.
            }
        }
        try {
            return LocalDate.parse(raw, LEGACY_TEXT_DATE).format(API_DATE);
        } catch (DateTimeParseException ignored) {
            return raw;
        }
    }

    private static boolean matches(ResolvedActivity row, String needle) {
        if (needle.isEmpty()) {
            return true;
        }
        return contains(row.activityName(), needle)
                || contains(row.farmerName(), needle)
                || contains(row.farmerMobile(), needle)
                || contains(row.crop(), needle)
                || contains(row.brand(), needle);
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private record ResolvedActivity(
            String id,
            String localId,
            String categoryName,
            String activityName,
            String farmerName,
            String farmerMobile,
            String crop,
            String brand,
            String village,
            Integer farmersCount,
            String remarks,
            String status,
            String activityDate,
            String createdAt,
            boolean hasPhotos,
            boolean expenseLinked,
            String createdBy,
            String tenantId) {

        private MobileActivityHistoryDto.ActivityHistoryRow toDto() {
            return new MobileActivityHistoryDto.ActivityHistoryRow(
                    id, localId, categoryName, activityName, farmerName, farmerMobile,
                    crop, brand, village, farmersCount, remarks, status, activityDate,
                    createdAt, hasPhotos, expenseLinked);
        }
    }
}
