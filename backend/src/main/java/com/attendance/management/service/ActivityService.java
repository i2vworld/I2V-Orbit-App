package com.attendance.management.service;

import com.attendance.management.dto.ActivityDto;
import com.attendance.management.dto.ActivityMetaDto;
import com.attendance.management.dto.ActivitySummaryDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.entity.GeneralActivity;
import com.attendance.management.entity.UserDetails;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.GeneralActivityRepository;
import com.attendance.management.repository.UserDetailsRepository;
import com.attendance.management.repository.specification.ActivitySpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Read-only activity queries over dbo.GeneralActivities.
 *
 * The table is a legacy text export: dates are ISO text, numeric columns are
 * strings, and brand/crop/grower fields are often blank. Nothing is written
 * back and blank values are never invented.
 */
@Service
@Transactional(readOnly = true)
public class ActivityService {

    static final int MAX_PAGE_SIZE = 200;
    static final int MAX_SUMMARY_DAYS = 366;

    private static final long META_CACHE_TTL_MILLIS = 5 * 60 * 1000L;
    private static final long SUMMARY_CACHE_TTL_MILLIS = 5 * 60 * 1000L;
    private static final int SUMMARY_CACHE_MAX_ENTRIES = 12;

    /**
     * Fast extractors for the JsonData payload. A full Jackson tree parse
     * costs ~1 ms per row, which is far too slow to repeat across tens of
     * thousands of rows on every analysis request; these patterns pull the
     * three needed fields directly and fall back to the flat columns when a
     * payload is missing or malformed.
     */
    private static final java.util.regex.Pattern REACH_PATTERN =
            java.util.regex.Pattern.compile(
                    "\"GeneralActivityFarmersCount\"\\s*:\\s*\"([^\"]*)\"");
    private static final java.util.regex.Pattern BRANDS_PATTERN =
            java.util.regex.Pattern.compile("\"BrandValue\"\\s*:\\s*\\[([^\\]]*)\\]");
    private static final java.util.regex.Pattern CROPS_PATTERN =
            java.util.regex.Pattern.compile("\"CropValue\"\\s*:\\s*\\[([^\\]]*)\\]");
    private static final java.util.regex.Pattern QUOTED_PATTERN =
            java.util.regex.Pattern.compile("\"([^\"]*)\"");

    private final GeneralActivityRepository generalActivityRepository;
    private final UserDetailsRepository userDetailsRepository;

    private final Object metaLock = new Object();
    private ActivityMetaDto cachedMeta;
    private long cachedMetaExpiresAt;
    private boolean metaRefreshRunning;

    private final Object summaryLock = new Object();
    private final Map<String, CachedSummary> summaryCache =
            new LinkedHashMap<>(8, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CachedSummary> eldest) {
                    return size() > SUMMARY_CACHE_MAX_ENTRIES;
                }
            };

    public ActivityService(
            GeneralActivityRepository generalActivityRepository,
            UserDetailsRepository userDetailsRepository) {
        this.generalActivityRepository = generalActivityRepository;
        this.userDetailsRepository = userDetailsRepository;
    }

    /**
     * Five distinct heap scans make the cold meta call very slow against
     * Azure, so the result is cached for five minutes with
     * stale-while-revalidate: an expired value is returned immediately while
     * a background thread refreshes the cache. ActivityMetaWarmup primes it
     * at startup so the first page load is already fast.
     */
    public ActivityMetaDto meta() {
        synchronized (metaLock) {
            long now = System.currentTimeMillis();
            if (cachedMeta != null) {
                if (now < cachedMetaExpiresAt) {
                    return cachedMeta;
                }
                if (!metaRefreshRunning) {
                    metaRefreshRunning = true;
                    Thread.ofVirtual().name("activity-meta-refresh").start(() -> {
                        try {
                            refreshMetaCache();
                        } catch (RuntimeException ex) {
                            // Keep serving the stale value; the next call retries.
                        } finally {
                            synchronized (metaLock) {
                                metaRefreshRunning = false;
                            }
                        }
                    });
                }
                return cachedMeta;
            }
            ActivityMetaDto meta = loadMeta();
            cachedMeta = meta;
            cachedMetaExpiresAt = System.currentTimeMillis() + META_CACHE_TTL_MILLIS;
            return meta;
        }
    }

    private ActivityMetaDto loadMeta() {
        String latestDate = generalActivityRepository.findLatestActivityDate();
        return new ActivityMetaDto(
                isBlank(latestDate) ? null : latestDate.trim().substring(0, 10),
                generalActivityRepository.count(),
                generalActivityRepository.findDistinctActivityValues(),
                generalActivityRepository.findDistinctBrands(),
                generalActivityRepository.findDistinctCrops());
    }

    private void refreshMetaCache() {
        ActivityMetaDto meta = loadMeta();
        synchronized (metaLock) {
            cachedMeta = meta;
            cachedMetaExpiresAt = System.currentTimeMillis() + META_CACHE_TTL_MILLIS;
        }
    }

    public PageResponse<ActivityDto> getActivities(
            LocalDate startDate,
            LocalDate endDate,
            String unit,
            String squad,
            String territory,
            String fot,
            List<String> activityTypes,
            int page,
            int size) {

        ResolvedRange range = resolveRange(startDate, endDate);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        Specification<GeneralActivity> specification = ActivitySpecifications.filtered(
                range.start(), range.end(), unit, squad, territory, fot, activityTypes);

        Page<GeneralActivity> result = generalActivityRepository.findAll(
                specification,
                PageRequest.of(safePage, safeSize,
                        Sort.by(Sort.Direction.DESC, "dateOfGeneralActivity")));

        Map<String, String> officerNames = loadOfficerNames(result.getContent());

        List<ActivityDto> rows = result.getContent().stream()
                .map(row -> toDto(row, officerNames))
                .toList();

        return new PageResponse<>(
                rows,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast());
    }

    public ActivitySummaryDto summary(
            LocalDate startDate,
            LocalDate endDate,
            String unit,
            String squad,
            String territory,
            String fot,
            List<String> activityTypes) {

        ResolvedRange range = resolveRange(startDate, endDate);
        if (range.start() != null && range.end() != null) {
            long days = ChronoUnit.DAYS.between(range.start(), range.end()) + 1;
            if (days > MAX_SUMMARY_DAYS) {
                throw new InvalidFilterException(
                        "The analysis range cannot be longer than "
                                + MAX_SUMMARY_DAYS + " days.");
            }
        }

        // The scan plus payload parsing is expensive on this unindexed heap,
        // and the analysis tab repeats the same filter combinations, so
        // results are reused for five minutes.
        String cacheKey = summaryCacheKey(range, unit, squad, territory, fot, activityTypes);
        synchronized (summaryLock) {
            CachedSummary cached = summaryCache.get(cacheKey);
            if (cached != null && System.currentTimeMillis() < cached.expiresAt()) {
                return cached.value();
            }
        }

        ActivitySummaryDto summary = computeSummary(
                range, unit, squad, territory, fot, activityTypes);

        synchronized (summaryLock) {
            summaryCache.put(
                    cacheKey,
                    new CachedSummary(
                            summary, System.currentTimeMillis() + SUMMARY_CACHE_TTL_MILLIS));
        }
        return summary;
    }

    private ActivitySummaryDto computeSummary(
            ResolvedRange range,
            String unit,
            String squad,
            String territory,
            String fot,
            List<String> activityTypes) {

        Specification<GeneralActivity> specification = ActivitySpecifications.filtered(
                range.start(), range.end(), unit, squad, territory, fot, activityTypes);

        List<Object[]> rows = generalActivityRepository.findSummaryRows(specification);

        int activities = rows.size();
        double reach = 0;
        double expense = 0;
        Set<String> brands = new java.util.HashSet<>();
        Set<String> types = new java.util.HashSet<>();

        Map<String, MutableBucket> byKind = new LinkedHashMap<>();
        Map<String, MutableBucket> byBrand = new LinkedHashMap<>();
        Map<String, MutableBucket> bySquad = new LinkedHashMap<>();
        Map<String, MutableBucket> byMonth = new LinkedHashMap<>();

        for (Object[] row : rows) {
            String kind = text(row[0]);
            String squadName = text(row[2]);
            String dateText = text(row[3]);
            double rowExpense = parseDouble(row[4]);
            ActivityPayload payload = parsePayload(text(row[6]), text(row[1]), null, text(row[5]));
            double rowReach = payload.reach();
            List<String> rowBrands = payload.brands();

            reach += rowReach;
            expense += rowExpense;
            if (kind != null) {
                types.add(kind);
            }

            accumulate(byKind, kind == null ? "Others" : kind, rowReach, rowExpense);
            accumulate(bySquad, squadName == null ? "—" : squadName, rowReach, rowExpense);
            accumulate(byMonth, monthKey(dateText), rowReach, rowExpense);

            if (rowBrands.isEmpty()) {
                accumulate(byBrand, "Unbranded", rowReach, rowExpense);
            } else {
                // Split the row evenly across its brands so totals stay honest.
                brands.addAll(rowBrands);
                double share = 1.0 / rowBrands.size();
                for (String brandName : rowBrands) {
                    accumulate(byBrand, brandName, rowReach * share, rowExpense * share);
                }
            }
        }

        return new ActivitySummaryDto(
                new ActivitySummaryDto.Kpis(
                        activities,
                        reach,
                        expense,
                        reach > 0 ? expense / reach : 0,
                        brands.size(),
                        types.size()),
                sorted(byKind),
                sorted(byBrand),
                sorted(bySquad),
                byMonth.entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .map(entry -> entry.getValue().toDto(entry.getKey()))
                        .toList());
    }

    /* ---------------- helpers ---------------- */

    private ResolvedRange resolveRange(LocalDate startDate, LocalDate endDate) {
        LocalDate start = startDate;
        LocalDate end = endDate;

        if (start == null && end == null) {
            String latestDate = generalActivityRepository.findLatestActivityDate();
            if (isBlank(latestDate)) {
                return new ResolvedRange(null, null);
            }
            LocalDate latest = LocalDate.parse(latestDate.trim().substring(0, 10));
            return new ResolvedRange(latest, latest);
        }
        if (start == null) {
            start = end;
        }
        if (end == null) {
            end = start;
        }
        if (start.isAfter(end)) {
            throw new InvalidFilterException("startDate must be on or before endDate.");
        }
        return new ResolvedRange(start, end);
    }

    private Map<String, String> loadOfficerNames(List<GeneralActivity> rows) {
        Set<String> officerIds = rows.stream()
                .map(GeneralActivity::getOfficerId)
                .filter(value -> !isBlank(value))
                .map(value -> value.trim())
                .collect(Collectors.toSet());

        if (officerIds.isEmpty()) {
            return Map.of();
        }

        Map<String, String> names = new HashMap<>();
        for (UserDetails user : userDetailsRepository.findByUserNameIn(officerIds)) {
            if (isBlank(user.getUserName())) {
                continue;
            }
            String name = joinName(user.getFirstName(), user.getLastName());
            if (name != null) {
                names.put(user.getUserName().trim(), name);
            }
        }
        return names;
    }

    private ActivityDto toDto(GeneralActivity row, Map<String, String> officerNames) {
        String officerId = text(row.getOfficerId());
        String officerName = officerId == null ? null : officerNames.get(officerId);

        List<String> photos = new ArrayList<>();
        addIfPresent(photos, row.getPhoto1());
        addIfPresent(photos, row.getPhoto2());
        addIfPresent(photos, row.getPhoto3());

        String dateText = text(row.getDateOfGeneralActivity());
        ActivityPayload payload = parsePayload(
                row.getJsonData(), row.getBrand(), row.getCrop(), row.getGrowersText());

        return new ActivityDto(
                row.getId(),
                text(row.getActivityValue()),
                dateText,
                text(row.getUnitName()),
                text(row.getSquadName()),
                text(row.getTerritoryName()),
                text(row.getFotName()),
                text(row.getVillage()),
                (int) payload.reach(),
                text(row.getRemarks()),
                officerId,
                officerName,
                photos,
                text(row.getLatitude()),
                text(row.getLongitude()),
                text(row.getAddress()),
                parseDouble(row.getExpenseText()),
                payload.brands(),
                payload.crops());
    }

    /**
     * Reads grower counts (reach), brand and crop arrays from the JsonData
     * payload. The flat mirror columns are blank in this database, so the
     * payload is the source of truth; the flat columns remain the fallback
     * when a payload is missing or malformed.
     */
    private static ActivityPayload parsePayload(
            String jsonData, String flatBrand, String flatCrop, String flatGrowers) {
        List<String> brands = splitList(flatBrand);
        List<String> crops = splitList(flatCrop);
        double reach = parseDouble(flatGrowers);

        if (isBlank(jsonData)) {
            return new ActivityPayload(brands, crops, reach);
        }

        java.util.regex.Matcher reachMatch = REACH_PATTERN.matcher(jsonData);
        if (reachMatch.find()) {
            String reachText = reachMatch.group(1).trim();
            if (!reachText.isEmpty()) {
                reach = parseDouble(reachText);
            }
        }

        java.util.regex.Matcher brandsMatch = BRANDS_PATTERN.matcher(jsonData);
        if (brandsMatch.find()) {
            List<String> parsed = parseQuotedList(brandsMatch.group(1));
            if (!parsed.isEmpty()) {
                brands = parsed;
            }
        }

        java.util.regex.Matcher cropsMatch = CROPS_PATTERN.matcher(jsonData);
        if (cropsMatch.find()) {
            List<String> parsed = parseQuotedList(cropsMatch.group(1));
            if (!parsed.isEmpty()) {
                crops = parsed;
            }
        }

        return new ActivityPayload(brands, crops, reach);
    }

    /** Extracts the quoted strings from a JSON array body such as {@code "A","B"}. */
    private static List<String> parseQuotedList(String arrayBody) {
        java.util.regex.Matcher matcher = QUOTED_PATTERN.matcher(arrayBody);
        List<String> values = new ArrayList<>();
        while (matcher.find()) {
            String value = text(matcher.group(1));
            if (value != null) {
                values.add(value);
            }
        }
        return values;
    }

    /** Splits a stored multi-value text column into trimmed non-blank items. */
    private static List<String> splitList(String value) {
        String trimmed = text(value);
        if (trimmed == null) {
            return List.of();
        }
        return java.util.Arrays.stream(trimmed.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    private static void addIfPresent(List<String> target, String value) {
        String trimmed = text(value);
        if (trimmed != null && (trimmed.startsWith("http://") || trimmed.startsWith("https://"))) {
            target.add(trimmed);
        }
    }

    private static void accumulate(Map<String, MutableBucket> buckets,
                                   String key,
                                   double reach,
                                   double expense) {
        MutableBucket bucket = buckets.computeIfAbsent(key, ignored -> new MutableBucket());
        bucket.activities += 1;
        bucket.reach += reach;
        bucket.expense += expense;
    }

    private static List<ActivitySummaryDto.Bucket> sorted(Map<String, MutableBucket> buckets) {
        return buckets.entrySet().stream()
                .sorted(Comparator
                        .<Map.Entry<String, MutableBucket>>comparingDouble(
                                entry -> entry.getValue().expense).reversed()
                        .thenComparing(entry -> entry.getValue().activities,
                                Comparator.reverseOrder()))
                .map(entry -> entry.getValue().toDto(entry.getKey()))
                .toList();
    }

    private static String monthKey(String dateText) {
        if (dateText == null || dateText.length() < 7) {
            return "unknown";
        }
        return dateText.substring(0, 7);
    }

    private static String joinName(String firstName, String lastName) {
        String first = text(firstName);
        String last = text(lastName);
        if (first == null && last == null) {
            return null;
        }
        if (first == null) {
            return last;
        }
        if (last == null) {
            return first;
        }
        return first + " " + last;
    }

    static String text(Object value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.toString().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    static double parseDouble(Object value) {
        String trimmed = text(value);
        if (trimmed == null) {
            return 0;
        }
        try {
            return Double.parseDouble(trimmed);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record ResolvedRange(LocalDate start, LocalDate end) {
    }

    private record ActivityPayload(List<String> brands, List<String> crops, double reach) {
    }

    private record CachedSummary(ActivitySummaryDto value, long expiresAt) {
    }

    private static String summaryCacheKey(
            ResolvedRange range,
            String unit,
            String squad,
            String territory,
            String fot,
            List<String> activityTypes) {
        String types = activityTypes == null || activityTypes.isEmpty()
                ? "*"
                : activityTypes.stream()
                        .filter(value -> value != null && !value.isBlank())
                        .map(value -> value.trim().toLowerCase(Locale.ROOT))
                        .sorted()
                        .collect(Collectors.joining(","));
        return range.start() + "|" + range.end() + "|" + unit + "|" + squad + "|"
                + territory + "|" + fot + "|" + types;
    }

    private static final class MutableBucket {
        private int activities;
        private double reach;
        private double expense;

        private ActivitySummaryDto.Bucket toDto(String key) {
            return new ActivitySummaryDto.Bucket(key, activities, reach, expense);
        }
    }
}
