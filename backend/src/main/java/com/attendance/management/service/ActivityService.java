package com.attendance.management.service;

import com.attendance.management.dto.ActivityDto;
import com.attendance.management.dto.ActivityMapDto;
import com.attendance.management.dto.ActivityMetaDto;
import com.attendance.management.dto.ActivitySummaryDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.entity.GeneralActivity;
import com.attendance.management.entity.UserDetails;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.GeneralActivityRepository;
import com.attendance.management.repository.UserDetailsRepository;
import com.attendance.management.repository.specification.ActivitySpecifications;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceAccessContext;
import com.attendance.management.security.WorkspaceScopeFilter;
import com.fasterxml.jackson.databind.JavaType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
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

    private static final Logger log = LoggerFactory.getLogger(ActivityService.class);
    private static final long SUMMARY_CACHE_TTL_MILLIS = 5 * 60 * 1000L;
    private static final int SUMMARY_CACHE_MAX_ENTRIES = 12;
    private static final String KEY_SEPARATOR = "\u001f";
    private static final String META_KEY = "activities-meta";
    private static final List<String> MAP_CATEGORIES =
            List.of("CP demo", "Seed demo", "Activities", "Growers");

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
    private static final java.util.regex.Pattern RETAILERS_PATTERN =
            java.util.regex.Pattern.compile(
                    "\"GeneralActivityRetailersCount\"\\s*:\\s*\"([^\"]*)\"");
    private static final java.util.regex.Pattern BRANDS_PATTERN =
            java.util.regex.Pattern.compile("\"BrandValue\"\\s*:\\s*\\[([^\\]]*)\\]");
    private static final java.util.regex.Pattern CROPS_PATTERN =
            java.util.regex.Pattern.compile("\"CropValue\"\\s*:\\s*\\[([^\\]]*)\\]");
    private static final java.util.regex.Pattern QUOTED_PATTERN =
            java.util.regex.Pattern.compile("\"([^\"]*)\"");

    private final GeneralActivityRepository generalActivityRepository;
    private final UserDetailsRepository userDetailsRepository;
    private final SnapshotCache snapshotCache;
    private final JavaType metaType;
    private final JavaType mapType;
    private final JavaType pageType;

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
            UserDetailsRepository userDetailsRepository,
            SnapshotCache snapshotCache) {
        this.generalActivityRepository = generalActivityRepository;
        this.userDetailsRepository = userDetailsRepository;
        this.snapshotCache = snapshotCache;
        this.metaType = snapshotCache.type(ActivityMetaDto.class);
        this.mapType = snapshotCache.type(ActivityMapDto.class);
        this.pageType = snapshotCache.type(PageResponse.class, ActivityDto.class);
    }

    /**
     * Five distinct heap scans make the cold meta call very slow against
     * Azure. The snapshot cache keeps it for five minutes, serves the previous
     * value while refreshing it, and persists it across restarts.
     */
    public ActivityMetaDto meta() {
        WorkspaceScopeFilter.activateCurrent();
        ActivityMetaDto snapshot = snapshotCache.get(
                META_KEY + KEY_SEPARATOR + scopeKey(), metaType, this::loadMeta, true);
        if (snapshot == null) {
            return null;
        }
        return new ActivityMetaDto(
                snapshot.latestDate(),
                snapshot.totalRecords(),
                canonicalActivityTypes(snapshot.activityTypes()),
                snapshot.brands(),
                snapshot.crops());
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

        WorkspaceScopeFilter.activateCurrent();
        ResolvedRange range = resolveRange(startDate, endDate);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        List<String> normalizedTypes = normalizeTypes(activityTypes);

        String key = activitiesKey(
                range, unit, squad, territory, fot, normalizedTypes, safePage, safeSize);
        boolean persistent = safePage == 0
                && safeSize == 100
                && isBlank(unit) && isBlank(squad) && isBlank(territory) && isBlank(fot)
                && normalizedTypes.isEmpty()
                && isLatestActivityDay(range);

        return snapshotCache.get(
                key,
                pageType,
                () -> computeActivities(
                        range, unit, squad, territory, fot,
                        normalizedTypes, safePage, safeSize),
                persistent);
    }

    /**
     * Ensures the unfiltered latest-day first page is cached. Called at
     * startup and by the scheduled refresh; the same per-key lock is shared
     * with live requests so the scan runs only once.
     */
    public void refreshDefaultFeed() {
        WorkspaceScopeFilter.activateCurrent();
        String latestDate = generalActivityRepository.findLatestActivityDate();
        if (isBlank(latestDate)) {
            return;
        }

        LocalDate latest = LocalDate.parse(latestDate.trim().substring(0, 10));
        ResolvedRange range = new ResolvedRange(latest, latest);

        long startedAt = System.nanoTime();
        snapshotCache.get(
                activitiesKey(range, null, null, null, null, List.of(), 0, 100),
                pageType,
                () -> computeActivities(range, null, null, null, null, List.of(), 0, 100),
                true);

        log.info("Activity latest-day feed ready in {} ms",
                (System.nanoTime() - startedAt) / 1_000_000);
    }

    /**
     * Aggregated map points across the four field-activity sources: CP demos,
     * seed demos, general activities and grower registrations. The selected
     * category filters the map; the category counts stay visible so the chips
     * can show every layer total.
     */
    public ActivityMapDto map(
            LocalDate startDate,
            LocalDate endDate,
            String unit,
            String squad,
            String territory,
            String fot,
            String category,
            List<String> activityTypes,
            List<String> brands,
            List<String> crops) {

        WorkspaceScopeFilter.activateCurrent();
        ResolvedRange range = resolveRange(startDate, endDate);
        String selectedCategory = isBlank(category) ? "" : category.trim();
        List<String> types = normalizedFilter(activityTypes);
        List<String> brandFilter = normalizedFilter(brands);
        List<String> cropFilter = normalizedFilter(crops);
        WorkspaceAccess access = WorkspaceAccessContext.current();
        Collection<String> allowedUsers = access.allEmployees()
                ? null : access.visibleUserNames();

        String key = mapKey(
                range, unit, squad, territory, fot, selectedCategory,
                types, brandFilter, cropFilter);
        boolean persistent = isDefaultMap(
                range, unit, squad, territory, fot, selectedCategory,
                types, brandFilter, cropFilter);

        return snapshotCache.get(
                key,
                mapType,
                () -> computeMap(
                        range, unit, squad, territory, fot, selectedCategory,
                        types, brandFilter, cropFilter, allowedUsers),
                persistent);
    }

    /** Warms the default MTD Activities map so the Map workspace opens fast. */
    public void refreshDefaultMap() {
        String latestText = generalActivityRepository.findLatestActivityDate();
        if (isBlank(latestText)) {
            return;
        }
        LocalDate latest = LocalDate.parse(latestText.trim().substring(0, 10));
        LocalDate monthStart = latest.withDayOfMonth(1);

        long startedAt = System.nanoTime();
        map(monthStart, latest, null, null, null, null, "Activities", null, null, null);
        log.info("Activity MTD map ready in {} ms",
                (System.nanoTime() - startedAt) / 1_000_000);
    }

    private ActivityMapDto computeMap(
            ResolvedRange range,
            String unit,
            String squad,
            String territory,
            String fot,
            String category,
            List<String> activityTypes,
            List<String> brands,
            List<String> crops,
            Collection<String> allowedUsers) {

        List<Object[]> rows = generalActivityRepository.findUnifiedMapRows(
                range.start().toString(),
                range.end().plusDays(1).toString(),
                unit, squad, territory, fot, allowedUsers);

        Set<String> typeFilter = activityTypes.stream()
                .map(ActivityService::typeKey)
                .collect(Collectors.toSet());
        Set<String> brandFilter = new java.util.HashSet<>(brands);
        Set<String> cropFilter = new java.util.HashSet<>(crops);
        String selectedCategory = category == null ? "" : category.trim();

        List<MapRow> parsed = new ArrayList<>();
        Map<String, CategoryAccumulator> categoryMap = new LinkedHashMap<>();
        Map<String, BreakdownAccumulator> byUnitMap = new LinkedHashMap<>();
        Map<String, BreakdownAccumulator> bySquadMap = new LinkedHashMap<>();
        Map<String, BreakdownAccumulator> byTerritoryMap = new LinkedHashMap<>();
        Map<String, BreakdownAccumulator> byBrandMap = new LinkedHashMap<>();
        Map<String, BreakdownAccumulator> byTypeMap = new LinkedHashMap<>();
        Set<String> brandOptions = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> cropOptions = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        long filteredActivities = 0;
        long filteredGrowers = 0;
        long filteredRetailers = 0;
        double filteredReach = 0;
        double filteredExpense = 0;

        for (Object[] row : rows) {
            String rawCategory = text(row[0]);
            final String rowCategory = rawCategory == null ? "Activities" : rawCategory;

            ActivityPayload payload = parsePayload(
                    text(row[5]), text(row[6]), text(row[7]), text(row[4]));

            for (String brand : payload.brands()) {
                if (!isBlank(brand)) {
                    brandOptions.add(brand.trim());
                }
            }
            for (String crop : payload.crops()) {
                if (!isBlank(crop)) {
                    cropOptions.add(crop.trim());
                }
            }

            if (!brandFilter.isEmpty() && payload.brands().stream()
                    .filter(value -> !isBlank(value))
                    .map(value -> value.trim().toLowerCase(Locale.ROOT))
                    .noneMatch(brandFilter::contains)) {
                continue;
            }
            if (!cropFilter.isEmpty() && payload.crops().stream()
                    .filter(value -> !isBlank(value))
                    .map(value -> value.trim().toLowerCase(Locale.ROOT))
                    .noneMatch(cropFilter::contains)) {
                continue;
            }

            double expense = parseDouble(row[3]);
            double growers;
            double retailers;
            if ("Activities".equalsIgnoreCase(rowCategory)) {
                growers = payload.reach();
                retailers = payload.retailers();
            } else {
                growers = 1;
                retailers = 0;
            }
            double reach = growers + retailers;

            CategoryAccumulator categoryAcc = categoryMap.computeIfAbsent(
                    rowCategory, ignored -> new CategoryAccumulator(rowCategory));
            categoryAcc.activities++;
            categoryAcc.reach += reach;
            categoryAcc.expense += expense;

            if (!selectedCategory.isEmpty()
                    && !selectedCategory.equalsIgnoreCase(rowCategory)) {
                continue;
            }
            if (!typeFilter.isEmpty()
                    && "Activities".equalsIgnoreCase(rowCategory)
                    && !typeFilter.contains(typeKey(text(row[13])))) {
                continue;
            }

            String detailedType = text(row[14]);
            if (isBlank(detailedType)) {
                detailedType = "Activities".equalsIgnoreCase(rowCategory)
                        ? (text(row[13]) == null ? "Activities" : text(row[13]))
                        : rowCategory;
            }

            filteredActivities++;
            filteredGrowers += Math.round(growers);
            filteredRetailers += Math.round(retailers);
            filteredReach += reach;
            filteredExpense += expense;

            String rowUnit = text(row[8]);
            String rowSquad = text(row[9]);
            String rowTerritory = text(row[10]);
            addBreakdown(byUnitMap, rowUnit == null ? "—" : rowUnit, expense, reach);
            addBreakdown(bySquadMap, rowSquad == null ? "—" : rowSquad, expense, reach);
            addBreakdown(byTerritoryMap, rowTerritory == null ? "—" : rowTerritory, expense, reach);
            addBreakdown(byTypeMap, detailedType, expense, reach);

            if (payload.brands().isEmpty()) {
                addBreakdown(byBrandMap, "Unbranded", expense, reach);
            } else {
                double brandShare = 1.0 / payload.brands().size();
                for (String brand : payload.brands()) {
                    addBreakdown(
                            byBrandMap,
                            isBlank(brand) ? "Unbranded" : brand.trim(),
                            expense * brandShare,
                            reach * brandShare);
                }
            }

            double latitude = parseDouble(row[1]);
            double longitude = parseDouble(row[2]);
            if (!validCoordinate(latitude, longitude)) {
                continue;
            }

            parsed.add(new MapRow(
                    latitude,
                    longitude,
                    expense,
                    reach,
                    rowCategory,
                    rowUnit,
                    rowSquad,
                    rowTerritory,
                    text(row[11]),
                    text(row[12])));
        }

        Map<String, PointAccumulator> pointMap = bucket(parsed, 0.01);
        if (pointMap.size() > 6_000) {
            pointMap = bucket(parsed, 0.05);
        }
        if (pointMap.size() > 6_000) {
            pointMap = bucket(parsed, 0.1);
        }

        List<ActivityMapDto.Point> points = pointMap.values().stream()
                .map(PointAccumulator::toDto)
                .sorted(Comparator.comparingLong(ActivityMapDto.Point::activities).reversed())
                .toList();

        double costPerFarmer = filteredReach > 0 ? filteredExpense / filteredReach : 0;

        List<ActivityMapDto.Category> categories = MAP_CATEGORIES.stream()
                .map(label -> {
                    CategoryAccumulator accumulator = categoryMap.get(label);
                    return accumulator == null
                            ? new ActivityMapDto.Category(label, 0, 0, 0)
                            : accumulator.toDto();
                })
                .toList();

        return new ActivityMapDto(
                range.start(),
                range.end(),
                new ActivityMapDto.Kpis(
                        filteredActivities,
                        filteredReach,
                        filteredExpense,
                        costPerFarmer,
                        filteredGrowers,
                        filteredRetailers),
                categories,
                toBreakdownList(byUnitMap),
                toBreakdownList(bySquadMap),
                toBreakdownList(byTerritoryMap),
                toBreakdownList(byBrandMap),
                toBreakdownList(byTypeMap),
                List.copyOf(brandOptions),
                List.copyOf(cropOptions),
                points);
    }

    private static void addBreakdown(
            Map<String, BreakdownAccumulator> buckets,
            String key,
            double expense,
            double reach) {
        BreakdownAccumulator accumulator = buckets.computeIfAbsent(
                key, ignored -> new BreakdownAccumulator());
        accumulator.activities++;
        accumulator.expense += expense;
        accumulator.reach += reach;
    }

    private static List<ActivityMapDto.BreakdownRow> toBreakdownList(
            Map<String, BreakdownAccumulator> buckets) {
        return buckets.entrySet().stream()
                .map(entry -> entry.getValue().toDto(entry.getKey()))
                .sorted(Comparator
                        .comparingDouble(ActivityMapDto.BreakdownRow::costPerFarmer)
                        .thenComparing(entry -> entry.activities(),
                                Comparator.reverseOrder()))
                .toList();
    }

    private static Map<String, PointAccumulator> bucket(List<MapRow> rows, double grid) {
        Map<String, PointAccumulator> points = new LinkedHashMap<>();
        for (MapRow row : rows) {
            long latitudeKey = Math.round(row.latitude() / grid);
            long longitudeKey = Math.round(row.longitude() / grid);
            String key = latitudeKey + ":" + longitudeKey;
            points.computeIfAbsent(key, ignored -> new PointAccumulator())
                    .add(row);
        }
        return points;
    }

    private boolean isDefaultMap(
            ResolvedRange range,
            String unit,
            String squad,
            String territory,
            String fot,
            String category,
            List<String> types,
            List<String> brands,
            List<String> crops) {
        if (!"Activities".equalsIgnoreCase(category)
                || !isBlank(unit) || !isBlank(squad) || !isBlank(territory) || !isBlank(fot)
                || !types.isEmpty() || !brands.isEmpty() || !crops.isEmpty()) {
            return false;
        }
        String latest = meta().latestDate();
        if (latest == null) {
            return false;
        }
        LocalDate latestDate = LocalDate.parse(latest);
        return range.end().equals(latestDate)
                && range.start().equals(latestDate.withDayOfMonth(1));
    }

    private static List<String> normalizedFilter(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return values.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .distinct()
                .sorted()
                .toList();
    }

    private static String mapKey(
            ResolvedRange range,
            String unit,
            String squad,
            String territory,
            String fot,
            String category,
            List<String> types,
            List<String> brands,
            List<String> crops) {
        return String.join(KEY_SEPARATOR,
                "activities-map-v2",
                scopeKey(),
                range.start().toString(),
                range.end().toString(),
                keyValue(unit),
                keyValue(squad),
                keyValue(territory),
                keyValue(fot),
                keyValue(category),
                String.join(",", types),
                String.join(",", brands),
                String.join(",", crops));
    }

    private static boolean validCoordinate(double latitude, double longitude) {
        return !Double.isNaN(latitude) && !Double.isNaN(longitude)
                && Math.abs(latitude) <= 90
                && Math.abs(longitude) <= 180
                && !(latitude == 0 && longitude == 0);
    }

    private static String typeKey(String value) {
        if (isBlank(value)) {
            return "others";
        }
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static String typeLabel(String value) {
        return switch (typeKey(value)) {
            case "farmerengagement" -> "Farmer Engagement";
            case "retailerengagement" -> "Retailer Engagement";
            case "generaladvertising" -> "General Advertising";
            case "trainingreview" -> "Training/Review";
            case "training" -> "Training";
            case "others" -> "Others";
            default -> value == null ? "Others" : value.trim();
        };
    }

    /** One display label per stored type key, e.g. FarmerEngagement + Farmer Engagement. */
    private static List<String> canonicalActivityTypes(List<String> values) {
        Map<String, String> labelsByKey = new HashMap<>();
        if (values != null) {
            for (String value : values) {
                labelsByKey.putIfAbsent(typeKey(value), typeLabel(value));
            }
        }
        labelsByKey.putIfAbsent("others", "Others");
        return labelsByKey.values().stream()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    private PageResponse<ActivityDto> computeActivities(
            ResolvedRange range,
            String unit,
            String squad,
            String territory,
            String fot,
            List<String> activityTypes,
            int page,
            int size) {

        Specification<GeneralActivity> specification = ActivitySpecifications.filtered(
                range.start(), range.end(), unit, squad, territory, fot, activityTypes);

        Page<GeneralActivity> result = generalActivityRepository.findAll(
                specification,
                PageRequest.of(page, size,
                        Sort.by(Sort.Direction.DESC, "dateOfGeneralActivity")
                                .and(Sort.by(Sort.Direction.DESC, "createdDate"))));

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

    private String activitiesKey(
            ResolvedRange range,
            String unit,
            String squad,
            String territory,
            String fot,
            List<String> activityTypes,
            int page,
            int size) {
        return String.join(KEY_SEPARATOR,
                "activities-feed",
                scopeKey(),
                keyValue(range.start()),
                keyValue(range.end()),
                keyValue(unit),
                keyValue(squad),
                keyValue(territory),
                keyValue(fot),
                String.join(",", activityTypes),
                Integer.toString(page),
                Integer.toString(size));
    }

    private static List<String> normalizeTypes(List<String> activityTypes) {
        if (activityTypes == null || activityTypes.isEmpty()) {
            return List.of();
        }
        return activityTypes.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .distinct()
                .sorted()
                .toList();
    }

    private boolean isLatestActivityDay(ResolvedRange range) {
        String latest = meta().latestDate();
        return latest != null
                && latest.equals(keyValue(range.start()))
                && latest.equals(keyValue(range.end()));
    }

    private static String keyValue(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    public ActivitySummaryDto summary(
            LocalDate startDate,
            LocalDate endDate,
            String unit,
            String squad,
            String territory,
            String fot,
            List<String> activityTypes) {

        WorkspaceScopeFilter.activateCurrent();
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
            String kind = typeLabel(text(row[0]));
            String squadName = text(row[2]);
            String dateText = text(row[3]);
            double rowExpense = parseDouble(row[4]);
            ActivityPayload payload = parsePayload(text(row[6]), text(row[1]), null, text(row[5]));
            double rowReach = payload.reach();
            List<String> rowBrands = payload.brands();

            reach += rowReach;
            expense += rowExpense;
            types.add(kind);

            accumulate(byKind, kind, rowReach, rowExpense);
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
            String latestDate = meta().latestDate();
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
        addIfPresent(photos, row.getPhoto4());
        addIfPresent(photos, row.getPhoto5());

        String dateText = text(row.getDateOfGeneralActivity());
        String storedKind = text(row.getGeneralActivityValue());
        if (storedKind == null) {
            storedKind = text(row.getActivityValue());
        }
        String kind = typeLabel(storedKind);
        ActivityPayload payload = parsePayload(
                row.getJsonData(), row.getBrand(), row.getCrop(), row.getGrowersText());

        return new ActivityDto(
                row.getId(),
                kind,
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
                payload.crops(),
                text(row.getCreatedDate()),
                parseRating(row.getRatingText()));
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
            return new ActivityPayload(brands, crops, reach, 0);
        }

        double retailers = 0;

        java.util.regex.Matcher reachMatch = REACH_PATTERN.matcher(jsonData);
        if (reachMatch.find()) {
            String reachText = reachMatch.group(1).trim();
            if (!reachText.isEmpty()) {
                reach = parseDouble(reachText);
            }
        }

        java.util.regex.Matcher retailersMatch = RETAILERS_PATTERN.matcher(jsonData);
        if (retailersMatch.find()) {
            String retailersText = retailersMatch.group(1).trim();
            if (!retailersText.isEmpty()) {
                retailers = parseDouble(retailersText);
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

        return new ActivityPayload(brands, crops, reach, retailers);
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
        if (trimmed != null && isSupportedPhotoUrl(trimmed) && !target.contains(trimmed)) {
            target.add(trimmed);
        }
    }

    private static boolean isSupportedPhotoUrl(String url) {
        if (url.startsWith("http://") || url.startsWith("https://")) {
            return true;
        }
        // Mobile uploads store root-relative API paths such as
        // /api/mobile/farmer-meetings/photos/<file>. Reject protocol-relative
        // URLs (//host/...) so only same-origin paths are accepted.
        return url.startsWith("/") && !url.startsWith("//");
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

    static int parseRating(String value) {
        String trimmed = text(value);
        if (trimmed == null) {
            return 0;
        }
        try {
            return Math.max(0, Math.min(5, Integer.parseInt(trimmed)));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record ResolvedRange(LocalDate start, LocalDate end) {
    }

    private record ActivityPayload(
            List<String> brands, List<String> crops, double reach, double retailers) {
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
        return scopeKey() + "|" + range.start() + "|" + range.end() + "|" + unit + "|" + squad + "|"
                + territory + "|" + fot + "|" + types;
    }

    private static String scopeKey() {
        return WorkspaceAccessContext.current().cacheKey();
    }

    private record MapRow(
            double latitude,
            double longitude,
            double expense,
            double reach,
            String type,
            String unit,
            String squad,
            String territory,
            String fot,
            String village) {
    }

    private static final class BreakdownAccumulator {
        private long activities;
        private double expense;
        private double reach;

        private ActivityMapDto.BreakdownRow toDto(String key) {
            return new ActivityMapDto.BreakdownRow(
                    key, activities, expense, reach,
                    reach > 0 ? expense / reach : 0);
        }
    }

    private static final class CategoryAccumulator {
        private final String label;
        private long activities;
        private double reach;
        private double expense;

        private CategoryAccumulator(String label) {
            this.label = label;
        }

        private String label() {
            return label;
        }

        private long activities() {
            return activities;
        }

        private ActivityMapDto.Category toDto() {
            return new ActivityMapDto.Category(label, activities, reach, expense);
        }
    }

    private static final class PointAccumulator {
        private double latitudeSum;
        private double longitudeSum;
        private double reach;
        private double expense;
        private long activities;
        private final Set<String> types = new java.util.LinkedHashSet<>();
        private String unit;
        private String squad;
        private String territory;
        private String fot;
        private String village;

        private void add(MapRow row) {
            latitudeSum += row.latitude();
            longitudeSum += row.longitude();
            reach += row.reach();
            expense += row.expense();
            activities++;
            types.add(row.type());
            if (unit == null) {
                unit = row.unit();
            }
            if (squad == null) {
                squad = row.squad();
            }
            if (territory == null) {
                territory = row.territory();
            }
            if (fot == null) {
                fot = row.fot();
            }
            if (village == null) {
                village = row.village();
            }
        }

        private ActivityMapDto.Point toDto() {
            double latitude = activities == 0 ? 0 : latitudeSum / activities;
            double longitude = activities == 0 ? 0 : longitudeSum / activities;
            String type = types.size() == 1 ? types.iterator().next() : "Mixed";
            return new ActivityMapDto.Point(
                    latitude, longitude, activities, reach, expense,
                    unit, squad, territory, fot, village, type);
        }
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
