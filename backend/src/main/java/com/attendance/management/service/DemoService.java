package com.attendance.management.service;

import com.attendance.management.dto.DemoSummaryDto;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.DemoQueryRepository;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceAccessContext;
import com.attendance.management.security.WorkspaceScopeFilter;
import com.fasterxml.jackson.databind.JavaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Read-only Demo workspace summary over dbo.Demos and dbo.SeedDemos.
 *
 * The flat brand columns are blank in this export; the product name is read
 * from the DemoDetails/SeedDemoDetails entry inside JsonData. Status and
 * efficacy are stored as the mobile app codes and are normalised here.
 */
@Service
@Transactional(readOnly = true)
public class DemoService {

    private static final String KEY_SEPARATOR = "\u001f";
    private static final List<String> STATUS_ORDER = List.of(
            "Demo initiated", "Field day", "Repeat application", "Terminated");
    private static final Pattern BRAND_NAME_PATTERN =
            Pattern.compile("\"BrandName\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern MOBILE_PATTERN =
            Pattern.compile("\"FarmerMobile\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern VILLAGE_PATTERN =
            Pattern.compile("\"Village\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern DEMO_QUANTITY_PATTERN =
            Pattern.compile("\"DemoQuantity\"\\s*:\\s*\"([^\"]+)\"");

    private final DemoQueryRepository repository;
    private final SnapshotCache snapshotCache;
    private final JavaType summaryType;

    public DemoService(DemoQueryRepository repository, SnapshotCache snapshotCache) {
        this.repository = repository;
        this.snapshotCache = snapshotCache;
        this.summaryType = snapshotCache.type(DemoSummaryDto.class);
    }

    public DemoSummaryDto summary(
            LocalDate startDate,
            LocalDate endDate,
            String source,
            String unit,
            String squad,
            String territory,
            String fot,
            List<String> brands,
            List<String> crops) {

        WorkspaceScopeFilter.activateCurrent();
        DateRange range = resolveRange(startDate, endDate);
        if (range == null) {
            return emptySummary(null, null);
        }

        String selectedSource = normalizeSource(source);
        String normalizedUnit = blankToNull(unit);
        String normalizedSquad = blankToNull(squad);
        String normalizedTerritory = blankToNull(territory);
        String normalizedFot = blankToNull(fot);
        List<String> brandFilter = normalizedFilter(brands);
        List<String> cropFilter = normalizedFilter(crops);
        WorkspaceAccess access = WorkspaceAccessContext.current();

        String key = summaryKey(
                range, selectedSource, normalizedUnit, normalizedSquad,
                normalizedTerritory, normalizedFot, brandFilter, cropFilter);

        return snapshotCache.get(
                key,
                summaryType,
                () -> compute(
                        range, selectedSource, normalizedUnit, normalizedSquad,
                        normalizedTerritory, normalizedFot, brandFilter, cropFilter,
                        access.allEmployees() ? null : access.visibleUserNames()),
                false);
    }

    private DemoSummaryDto compute(
            DateRange range,
            String source,
            String unit,
            String squad,
            String territory,
            String fot,
            List<String> brands,
            List<String> crops,
            java.util.Collection<String> allowedUsers) {

        List<DemoRecord> all = loadRecords(range, allowedUsers);
        List<DemoRecord> filtered = all.stream()
                .filter(row -> matches(unit, row.unit()))
                .filter(row -> matches(squad, row.squad()))
                .filter(row -> matches(territory, row.territory()))
                .filter(row -> matches(fot, row.fot()))
                .filter(row -> matchesAny(brands, row.product()))
                .filter(row -> matchesAny(crops, row.crop()))
                .toList();

        long cpDemos = filtered.stream().filter(row -> "CP".equals(row.source())).count();
        long seedDemos = filtered.stream().filter(row -> "Seed".equals(row.source())).count();

        List<DemoRecord> rows = source.isEmpty()
                ? filtered
                : filtered.stream().filter(row -> source.equalsIgnoreCase(row.source())).toList();

        long growers = rows.stream().map(DemoRecord::growerKey)
                .filter(DemoService::notBlank).distinct().count();
        long fots = rows.stream().map(DemoRecord::fot)
                .filter(DemoService::notBlank).distinct().count();
        long brandCount = rows.stream().map(DemoRecord::product)
                .filter(value -> notBlank(value) && !"Unbranded".equals(value))
                .distinct().count();

        long rated = rows.stream().filter(row -> !row.efficacy().isEmpty()).count();
        long good = rows.stream().filter(row -> "Good".equals(row.efficacy())).count();
        int goodPercent = rated > 0 ? (int) Math.round(good * 100.0 / rated) : 0;

        DemoSummaryDto.Kpis kpis = new DemoSummaryDto.Kpis(
                rows.size(), cpDemos, seedDemos, growers, fots, brandCount,
                rated, good, goodPercent);

        List<DemoSummaryDto.StatusCount> statuses = buildStatuses(rows);
        List<DemoSummaryDto.Bucket> byBrand = countBuckets(rows, DemoRecord::product, 10);
        List<DemoSummaryDto.Bucket> byCrop = countBuckets(rows, DemoRecord::crop, 10);
        List<DemoSummaryDto.Bucket> byUnit = countBuckets(rows, DemoRecord::unit, 10);
        List<DemoSummaryDto.Bucket> bySquad = countBuckets(rows, DemoRecord::squad, 10);
        List<DemoSummaryDto.Bucket> byTerritory = countBuckets(rows, DemoRecord::territory, 10);
        List<DemoSummaryDto.Bucket> byFot = countBuckets(rows, DemoRecord::fot, 10);

        List<DemoSummaryDto.ProductRow> products = buildProducts(rows);
        List<DemoSummaryDto.CropRow> cropRows = buildCrops(rows);
        List<DemoSummaryDto.GrowerRow> growerRows = buildGrowers(rows);
        List<DemoSummaryDto.DemoRow> demoRows = rows.stream()
                .sorted(Comparator.comparing(DemoRecord::date,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toDto)
                .toList();

        Set<String> brandOptions = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> cropOptions = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (DemoRecord row : all) {
            if (notBlank(row.product()) && !"Unbranded".equals(row.product())) {
                brandOptions.add(row.product());
            }
            if (notBlank(row.crop())) {
                cropOptions.add(row.crop());
            }
        }

        Map<String, DemoSummaryDto.GeoOption> geoMap = new LinkedHashMap<>();
        for (DemoRecord row : all) {
            if (!notBlank(row.unit())) {
                continue;
            }
            String geoKey = String.join(KEY_SEPARATOR,
                    value(row.unit()), value(row.squad()),
                    value(row.territory()), value(row.fot()));
            geoMap.putIfAbsent(geoKey, new DemoSummaryDto.GeoOption(
                    row.unit(), row.squad(), row.territory(), row.fot()));
        }

        List<DemoSummaryDto.GeoOption> geo = geoMap.values().stream()
                .sorted(Comparator
                        .comparing((DemoSummaryDto.GeoOption option) -> value(option.unit()))
                        .thenComparing(option -> value(option.squad()))
                        .thenComparing(option -> value(option.territory()))
                        .thenComparing(option -> value(option.fot())))
                .toList();

        return new DemoSummaryDto(
                range.start(),
                range.end(),
                kpis,
                statuses,
                byBrand,
                byCrop,
                byUnit,
                bySquad,
                byTerritory,
                byFot,
                products,
                cropRows,
                growerRows,
                demoRows,
                geo,
                List.copyOf(brandOptions),
                List.copyOf(cropOptions));
    }

    private List<DemoRecord> loadRecords(DateRange range,
                                        java.util.Collection<String> allowedUsers) {
        List<Object[]> rows = repository.loadRows(
                range.start().toString(),
                range.end().plusDays(1).toString(),
                allowedUsers);
        List<DemoRecord> records = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            String source = text(row[0]);
            String id = text(row[1]);
            String farmer = text(row[2]);
            String mobile = text(row[3]);
            String localId = text(row[4]);
            String crop = text(row[5]);
            double acres = parseDouble(row[6]);
            String efficacy = efficacyLabel(text(row[7]));
            String status = statusLabel(text(row[8]));
            String date = shortDate(text(row[9]));
            String unit = text(row[10]);
            String squad = text(row[11]);
            String territory = text(row[12]);
            String fot = text(row[13]);
            String village = text(row[14]);
            String quantity = text(row[15]);
            String json = text(row[16]);

            String product = jsonValue(json, BRAND_NAME_PATTERN);
            if (!notBlank(product) || "Select".equalsIgnoreCase(product)) {
                product = "Unbranded";
            }
            if (!notBlank(mobile)) {
                mobile = jsonValue(json, MOBILE_PATTERN);
            }
            if (!notBlank(village)) {
                village = jsonValue(json, VILLAGE_PATTERN);
            }
            if (!notBlank(village)) {
                village = fot;
            }
            if (!notBlank(quantity)) {
                quantity = jsonValue(json, DEMO_QUANTITY_PATTERN);
            }

            String growerKey = firstNotBlank(localId, mobile, farmer);
            records.add(new DemoRecord(
                    source == null ? "CP" : source,
                    id,
                    farmer,
                    mobile,
                    growerKey,
                    product,
                    crop,
                    quantity,
                    acres,
                    efficacy,
                    status,
                    date,
                    unit,
                    squad,
                    territory,
                    fot,
                    village));
        }
        return records;
    }

    private List<DemoSummaryDto.StatusCount> buildStatuses(List<DemoRecord> rows) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (DemoRecord row : rows) {
            counts.merge(row.status() == null ? "Other" : row.status(), 1L, Long::sum);
        }
        List<DemoSummaryDto.StatusCount> result = new ArrayList<>();
        for (String label : STATUS_ORDER) {
            result.add(new DemoSummaryDto.StatusCount(
                    label.toLowerCase(Locale.ROOT).replace(' ', '-'),
                    label,
                    counts.getOrDefault(label, 0L)));
        }
        counts.forEach((label, count) -> {
            if (!STATUS_ORDER.contains(label) && count > 0) {
                result.add(new DemoSummaryDto.StatusCount(
                        label.toLowerCase(Locale.ROOT).replace(' ', '-'),
                        label,
                        count));
            }
        });
        return result;
    }

    private List<DemoSummaryDto.ProductRow> buildProducts(List<DemoRecord> rows) {
        Map<String, DemoEfficacy> map = new LinkedHashMap<>();
        for (DemoRecord row : rows) {
            DemoEfficacy acc = map.computeIfAbsent(
                    row.product() == null ? "Unbranded" : row.product(),
                    ignored -> new DemoEfficacy());
            acc.demos++;
            acc.acres += row.acres();
            if (notBlank(row.growerKey())) {
                acc.growers.add(row.growerKey());
            }
            acc.count(row.efficacy());
        }
        return map.entrySet().stream()
                .map(entry -> entry.getValue().toProduct(entry.getKey()))
                .sorted(Comparator.comparingLong(DemoSummaryDto.ProductRow::demos).reversed()
                        .thenComparing(DemoSummaryDto.ProductRow::product))
                .toList();
    }

    private List<DemoSummaryDto.CropRow> buildCrops(List<DemoRecord> rows) {
        Map<String, DemoEfficacy> map = new LinkedHashMap<>();
        for (DemoRecord row : rows) {
            DemoEfficacy acc = map.computeIfAbsent(
                    row.crop() == null ? "Unspecified" : row.crop(),
                    ignored -> new DemoEfficacy());
            acc.demos++;
            acc.acres += row.acres();
            if (notBlank(row.growerKey())) {
                acc.growers.add(row.growerKey());
            }
            acc.count(row.efficacy());
        }
        return map.entrySet().stream()
                .map(entry -> entry.getValue().toCrop(entry.getKey()))
                .sorted(Comparator.comparingLong(DemoSummaryDto.CropRow::demos).reversed()
                        .thenComparing(DemoSummaryDto.CropRow::crop))
                .toList();
    }

    private List<DemoSummaryDto.GrowerRow> buildGrowers(List<DemoRecord> rows) {
        Map<String, GrowerAccumulator> map = new LinkedHashMap<>();
        for (DemoRecord row : rows) {
            if (!notBlank(row.growerKey())) {
                continue;
            }
            GrowerAccumulator acc = map.computeIfAbsent(
                    row.growerKey(), ignored -> new GrowerAccumulator());
            acc.name = firstNotBlank(acc.name, row.farmer());
            acc.mobile = firstNotBlank(acc.mobile, row.mobile());
            acc.village = firstNotBlank(acc.village, row.village());
            acc.fot = firstNotBlank(acc.fot, row.fot());
            acc.demos++;
            acc.acres += row.acres();
            if (notBlank(row.product())) {
                acc.brands.add(row.product());
            }
            if (notBlank(row.crop())) {
                acc.crops.add(row.crop());
            }
        }
        return map.entrySet().stream()
                .map(entry -> entry.getValue().toDto(entry.getKey()))
                .sorted(Comparator.comparingLong(DemoSummaryDto.GrowerRow::demos).reversed()
                        .thenComparing(DemoSummaryDto.GrowerRow::name,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .limit(400)
                .toList();
    }

    private DemoSummaryDto.DemoRow toDto(DemoRecord row) {
        return new DemoSummaryDto.DemoRow(
                row.id(),
                row.source(),
                row.farmer(),
                row.mobile(),
                row.product(),
                row.crop(),
                row.quantity(),
                row.date(),
                row.status(),
                row.efficacy(),
                row.acres(),
                row.village(),
                row.unit(),
                row.squad(),
                row.territory(),
                row.fot());
    }

    private List<DemoSummaryDto.Bucket> countBuckets(
            List<DemoRecord> rows,
            Function<DemoRecord, String> keyExtractor,
            int limit) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (DemoRecord row : rows) {
            String key = keyExtractor.apply(row);
            if (!notBlank(key)) {
                continue;
            }
            counts.merge(key, 1L, Long::sum);
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER)))
                .limit(limit)
                .map(entry -> new DemoSummaryDto.Bucket(entry.getKey(), entry.getValue()))
                .toList();
    }

    private DateRange resolveRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null && endDate == null) {
            LocalDate latest = parseDate(repository.findLatestDate());
            return latest == null ? null : new DateRange(latest, latest);
        }
        LocalDate start = startDate != null ? startDate : endDate;
        LocalDate end = endDate != null ? endDate : startDate;
        if (start.isAfter(end)) {
            throw new InvalidFilterException("startDate must be on or before endDate.");
        }
        return new DateRange(start, end);
    }

    private String summaryKey(
            DateRange range,
            String source,
            String unit,
            String squad,
            String territory,
            String fot,
            List<String> brands,
            List<String> crops) {
        return String.join(KEY_SEPARATOR,
                "demos-summary-v2",
                WorkspaceAccessContext.current().cacheKey(),
                range.start().toString(),
                range.end().toString(),
                value(source),
                value(unit),
                value(squad),
                value(territory),
                value(fot),
                String.join(",", brands),
                String.join(",", crops));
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

    private static boolean matches(String filter, String value) {
        return filter == null || value == null
                ? filter == null
                : filter.equalsIgnoreCase(value);
    }

    private static boolean matchesAny(List<String> filters, String value) {
        if (filters == null || filters.isEmpty()) {
            return true;
        }
        if (value == null) {
            return false;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return filters.contains(normalized);
    }

    private static String normalizeSource(String source) {
        if (source == null || source.isBlank()) {
            return "";
        }
        String value = source.trim();
        if ("CP".equalsIgnoreCase(value)) {
            return "CP";
        }
        if ("SEED".equalsIgnoreCase(value) || "SEED DEMO".equalsIgnoreCase(value)) {
            return "Seed";
        }
        return "";
    }

    private static String statusLabel(String value) {
        if (!notBlank(value)) {
            return "Other";
        }
        return switch (value.trim()) {
            case "DemoInitiated" -> "Demo initiated";
            case "FieldDay" -> "Field day";
            case "RepeatSpray", "RepeatVisit" -> "Repeat application";
            case "Terminated" -> "Terminated";
            default -> value.trim();
        };
    }

    private static String efficacyLabel(String value) {
        if (!notBlank(value)) {
            return "";
        }
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "good" -> "Good";
            case "average" -> "Average";
            case "bad" -> "Bad";
            default -> "";
        };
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

    private static String shortDate(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() >= 10 ? trimmed.substring(0, 10) : trimmed;
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim().substring(0, 10));
        } catch (DateTimeParseException | StringIndexOutOfBoundsException ex) {
            return null;
        }
    }

    private static double parseDouble(Object value) {
        String text = text(value);
        if (text == null) {
            return 0;
        }
        try {
            return Double.parseDouble(text.replace(",", ""));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.toString().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String blankToNull(String value) {
        return notBlank(value) ? value.trim() : null;
    }

    private static String firstNotBlank(String... values) {
        for (String value : values) {
            if (notBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private static String value(String value) {
        return value == null ? "" : value;
    }

    private DemoSummaryDto emptySummary(LocalDate startDate, LocalDate endDate) {
        return new DemoSummaryDto(
                startDate, endDate,
                new DemoSummaryDto.Kpis(0, 0, 0, 0, 0, 0, 0, 0, 0),
                STATUS_ORDER.stream()
                        .map(label -> new DemoSummaryDto.StatusCount(
                                label.toLowerCase(Locale.ROOT).replace(' ', '-'),
                                label, 0))
                        .toList(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of());
    }

    private record DateRange(LocalDate start, LocalDate end) {
    }

    private record DemoRecord(
            String source,
            String id,
            String farmer,
            String mobile,
            String growerKey,
            String product,
            String crop,
            String quantity,
            double acres,
            String efficacy,
            String status,
            String date,
            String unit,
            String squad,
            String territory,
            String fot,
            String village) {
    }

    private static final class DemoEfficacy {
        private long demos;
        private double acres;
        private final Set<String> growers = new LinkedHashSet<>();
        private long good;
        private long average;
        private long bad;

        private void count(String efficacy) {
            switch (efficacy) {
                case "Good" -> good++;
                case "Average" -> average++;
                case "Bad" -> bad++;
                default -> {
                    // Pending.
                }
            }
        }

        private long pending() {
            return Math.max(demos - good - average - bad, 0);
        }

        private int goodPercent() {
            long rated = good + average + bad;
            return rated == 0 ? 0 : (int) Math.round(good * 100.0 / rated);
        }

        private DemoSummaryDto.ProductRow toProduct(String product) {
            return new DemoSummaryDto.ProductRow(
                    product, demos, acres, growers.size(),
                    good, average, bad, pending(), goodPercent());
        }

        private DemoSummaryDto.CropRow toCrop(String crop) {
            return new DemoSummaryDto.CropRow(
                    crop, demos, acres, growers.size(),
                    good, average, bad, pending(), goodPercent());
        }
    }

    private static final class GrowerAccumulator {
        private String name;
        private String mobile;
        private String village;
        private String fot;
        private long demos;
        private double acres;
        private final Set<String> brands = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        private final Set<String> crops = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        private DemoSummaryDto.GrowerRow toDto(String key) {
            return new DemoSummaryDto.GrowerRow(
                    key, name, mobile, village, fot, demos, acres,
                    String.join(", ", brands), String.join(", ", crops));
        }
    }
}
