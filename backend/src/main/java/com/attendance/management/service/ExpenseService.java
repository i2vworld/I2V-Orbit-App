package com.attendance.management.service;

import com.attendance.management.dto.ExpenseDashboardDto;
import com.attendance.management.dto.ExpenseAnalyticsDto;
import com.attendance.management.dto.ExpenseClaimDto;
import com.attendance.management.dto.ExpenseMisRow;
import com.attendance.management.dto.ExpenseReportDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.ExpenseQueryRepository;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceAccessContext;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * Builds the read-only expense dashboard from dbo.Expense and
 * dbo.ExpenseTracker. The source tables store dates and amounts as text, so
 * values are normalised and aggregated once, then filtered for the selected
 * date range.
 */
@Service
@Transactional(readOnly = true)
public class ExpenseService {

    private static final Logger log = LoggerFactory.getLogger(ExpenseService.class);
    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Kolkata");
    private static final long DATASET_TTL_MILLIS = 5L * 60 * 1000;
    private static final long MAX_RANGE_DAYS = 731;
    private static final String KEY_SEPARATOR = "\u001f";

    private final ExpenseQueryRepository repository;
    private final ObjectMapper objectMapper;
    private final SnapshotCache snapshotCache;
    private final JavaType dashboardType;
    private final JavaType reportType;

    private volatile Dataset dataset;
    private volatile long datasetLoadedAt;

    public ExpenseService(
            ExpenseQueryRepository repository,
            ObjectMapper objectMapper,
            SnapshotCache snapshotCache) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.snapshotCache = snapshotCache;
        this.dashboardType = snapshotCache.type(ExpenseDashboardDto.class);
        this.reportType = snapshotCache.type(ExpenseReportDto.class);
    }

    public ExpenseDashboardDto dashboard(LocalDate startDate, LocalDate endDate) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        Dataset data = scopedDataset(dataset(), access);
        Range range = resolveRange(startDate, endDate, data);

        if (range.start() == null || range.end() == null) {
            return emptyDashboard(data);
        }

        String key = String.join(KEY_SEPARATOR,
                "expense-dashboard",
                access.cacheKey(),
                range.start().toString(),
                range.end().toString());
        return snapshotCache.get(
                key,
                dashboardType,
                () -> buildDashboard(data, range.start(), range.end()),
                false);
    }

    public PageResponse<ExpenseClaimDto> claims(
            LocalDate startDate,
            LocalDate endDate,
            String status,
            String search,
            int page,
            int size) {
        return claims(startDate, endDate, status, search, null, page, size);
    }

    public PageResponse<ExpenseClaimDto> claims(
            LocalDate startDate,
            LocalDate endDate,
            String status,
            String search,
            String userId,
            int page,
            int size) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        Dataset data = scopedDataset(dataset(), access);
        Range range = resolveRange(startDate, endDate, data);
        String statusKey = trimToNull(status);
        String userIdKey = trimToNull(userId);
        String needle = trimToNull(search);
        if (needle != null) {
            needle = needle.toLowerCase(Locale.ROOT);
        }
        final String searchNeedle = needle;
        List<ExpenseClaimDto> filtered = data.claims().stream()
                .filter(claim -> range.start() == null || !claim.date().isBefore(range.start()))
                .filter(claim -> range.end() == null || !claim.date().isAfter(range.end()))
                .filter(claim -> statusKey == null || "all".equalsIgnoreCase(statusKey)
                        || claim.statusKey().equalsIgnoreCase(statusKey))
                .filter(claim -> userIdKey == null
                        || (claim.userId() != null && userIdKey.equalsIgnoreCase(claim.userId().trim())))
                .filter(claim -> searchNeedle == null || containsAny(searchNeedle,
                        claim.id(), claim.userId(), claim.name(), claim.activity(), claim.type(),
                        claim.unit(), claim.squad(), claim.territory(), claim.remarks()))
                .sorted(Comparator.comparing(ParsedClaim::date).reversed()
                        .thenComparing(ParsedClaim::id,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .map(this::toClaimDto)
                .toList();
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        int from = Math.min(filtered.size(), safePage * safeSize);
        int to = Math.min(filtered.size(), from + safeSize);
        int totalPages = filtered.isEmpty() ? 0 : (filtered.size() + safeSize - 1) / safeSize;
        return new PageResponse<>(
                filtered.subList(from, to), safePage, safeSize, filtered.size(), totalPages,
                safePage == 0, safePage >= Math.max(totalPages - 1, 0));
    }

    /**
     * Flat rows for the monthly MIS workbook. This mirrors the exported
     * dbo.ExpenseTracker columns instead of the aggregated dashboard view.
     *
     * <p>The legacy export contains exact duplicate business rows (different
     * _id/CreatedDate only) and one row per FOT split share. Exact duplicates
     * are removed first, then FOT shares for the same expense group
     * (date/squad/territory/category/description/vendor) are merged and their
     * amounts summed so the report shows one line per expense with the true
     * total amount.</p>
     */
    public List<ExpenseMisRow> mis(LocalDate startDate, LocalDate endDate) {
        Dataset data = scopedDataset(dataset(), WorkspaceAccessContext.current());
        Range range = resolveRange(startDate, endDate, data);
        if (range.start() == null || range.end() == null) {
            return List.of();
        }

        // First remove exact duplicate source lines (same business values,
        // different _id/CreatedDate). Then merge FOT splits into one row.
        Set<MisSourceKey> seenSources = new HashSet<>();
        Map<MisGroupKey, MisGroupAccumulator> grouped = new LinkedHashMap<>();
        for (ParsedSpend row : data.spend()) {
            if (row.date().isBefore(range.start()) || row.date().isAfter(range.end())) {
                continue;
            }
            String description = trimToNull(row.description());
            String vendor = "Unspecified".equalsIgnoreCase(row.vendor())
                    ? null
                    : trimToNull(row.vendor());
            long amountCents = Math.round(row.amount() * 100.0);
            MisSourceKey sourceKey = new MisSourceKey(
                    row.date(),
                    row.reportMonth(),
                    row.reportYear(),
                    normalizeKey(row.category()),
                    normalizeKey(row.segment()),
                    normalizeKey(row.unit()),
                    normalizeKey(row.squad()),
                    normalizeKey(row.territory()),
                    normalizeKey(row.fot()),
                    normalizeKey(row.activity()),
                    normalizeKey(description),
                    normalizeKey(row.product()),
                    normalizeKey(row.crop()),
                    normalizeKey(vendor),
                    amountCents);
            if (!seenSources.add(sourceKey)) {
                continue;
            }
            MisGroupKey groupKey = new MisGroupKey(
                    row.date(),
                    row.reportMonth(),
                    row.reportYear(),
                    normalizeKey(row.squad()),
                    normalizeKey(row.territory()),
                    normalizeKey(row.category()),
                    normalizeKey(description),
                    normalizeKey(vendor));
            grouped.computeIfAbsent(groupKey, ignored -> new MisGroupAccumulator(
                            row.squad(),
                            row.territory(),
                            row.category(),
                            description,
                            vendor))
                    .add(amountCents);
        }

        return grouped.entrySet().stream()
                .map(entry -> {
                    MisGroupKey key = entry.getKey();
                    MisGroupAccumulator value = entry.getValue();
                    return new ExpenseMisRow(
                            key.date(),
                            Month.of(key.reportMonth())
                                    .getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                            key.reportYear(),
                            value.squad,
                            value.territory,
                            value.category,
                            value.description,
                            value.vendor,
                            Math.round(value.amountCents) / 100.0);
                })
                .sorted(Comparator
                        .comparing(ExpenseMisRow::date)
                        .thenComparing(row -> nullToEmpty(row.squad()), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(row -> nullToEmpty(row.territory()), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(row -> nullToEmpty(row.category()), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(row -> nullToEmpty(row.description()), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(row -> nullToEmpty(row.vendor()), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private record MisSourceKey(
            LocalDate date,
            int reportMonth,
            int reportYear,
            String category,
            String segment,
            String unit,
            String squad,
            String territory,
            String fot,
            String activity,
            String description,
            String product,
            String crop,
            String vendor,
            long amountCents) {
    }

    private record MisGroupKey(
            LocalDate date,
            int reportMonth,
            int reportYear,
            String squad,
            String territory,
            String category,
            String description,
            String vendor) {
    }

    private static final class MisGroupAccumulator {
        private final String squad;
        private final String territory;
        private final String category;
        private final String description;
        private final String vendor;
        private long amountCents;

        private MisGroupAccumulator(String squad,
                                    String territory,
                                    String category,
                                    String description,
                                    String vendor) {
            this.squad = squad;
            this.territory = territory;
            this.category = category;
            this.description = description;
            this.vendor = vendor;
        }

        private void add(long cents) {
            amountCents += cents;
        }
    }

    private static String normalizeKey(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null
                ? null
                : trimmed.replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public ExpenseAnalyticsDto analytics(
            LocalDate startDate,
            LocalDate endDate,
            String view,
            String unit,
            String squad,
            String territory,
            String fot,
            String search,
            int page,
            int size) {
        Dataset data = scopedDataset(dataset(), WorkspaceAccessContext.current());
        Range range = resolveRange(startDate, endDate, data);
        String mode = firstNonBlank(view, "month").toLowerCase(Locale.ROOT);
        if (!Set.of("month", "territory", "fot", "activity", "outliers", "analysis")
                .contains(mode)) {
            mode = "month";
        }
        final String selectedMode = mode;
        String needle = trimToNull(search);
        if (needle != null) {
            needle = needle.toLowerCase(Locale.ROOT);
        }
        final String searchNeedle = needle;
        List<ParsedSpend> filtered = data.spend().stream()
                .filter(row -> range.start() == null || !row.date().isBefore(range.start()))
                .filter(row -> range.end() == null || !row.date().isAfter(range.end()))
                .filter(row -> matches(row.unit(), unit))
                .filter(row -> matches(row.squad(), squad))
                .filter(row -> matches(row.territory(), territory))
                .filter(row -> matches(row.fot(), fot))
                .filter(row -> searchNeedle == null || containsAny(searchNeedle,
                        row.category(), row.segment(), row.unit(), row.squad(), row.territory(),
                        row.fot(), row.activity(), row.product(), row.crop(), row.vendor()))
                .toList();

        Map<String, BucketAccumulator> grouped = new LinkedHashMap<>();
        if (!"outliers".equals(selectedMode)) {
            for (ParsedSpend row : filtered) {
                if (row.amount() <= 0) continue;
                String key = switch (selectedMode) {
                    case "territory" -> row.territory();
                    case "fot" -> row.fot();
                    case "activity" -> row.activity();
                    case "analysis" -> row.segment();
                    default -> YearMonth.from(row.date()).toString();
                };
                grouped.computeIfAbsent(firstNonBlank(key, "Unspecified"),
                                ignored -> new BucketAccumulator())
                        .add(row.amount());
            }
        }
        List<ExpenseAnalyticsDto.Bucket> groups = grouped.entrySet().stream()
                .map(entry -> new ExpenseAnalyticsDto.Bucket(
                        entry.getKey(), round(entry.getValue().amount), entry.getValue().count))
                .sorted(Comparator.comparingDouble(ExpenseAnalyticsDto.Bucket::amount).reversed()
                        .thenComparing(ExpenseAnalyticsDto.Bucket::label,
                                String.CASE_INSENSITIVE_ORDER))
                .toList();

        List<ParsedSpend> orderedRows = new ArrayList<>(filtered);
        if ("outliers".equals(selectedMode)) {
            orderedRows.sort(Comparator.comparingDouble(ParsedSpend::amount).reversed()
                    .thenComparing(ParsedSpend::date, Comparator.reverseOrder()));
        } else {
            orderedRows.sort(Comparator.comparing(ParsedSpend::date).reversed()
                    .thenComparingDouble(ParsedSpend::amount).reversed());
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 200);
        int from = Math.min(orderedRows.size(), safePage * safeSize);
        int to = Math.min(orderedRows.size(), from + safeSize);
        List<ExpenseAnalyticsDto.SpendLine> rows = orderedRows.subList(from, to).stream()
                .map(ExpenseService::toSpendLine)
                .toList();
        double totalAmount = filtered.stream().mapToDouble(ParsedSpend::amount).sum();

        return new ExpenseAnalyticsDto(
                range.start(), range.end(), selectedMode, filtered.size(),
                round(totalAmount),
                distinctSpendValues(data.spend(), ParsedSpend::unit),
                distinctSpendValues(data.spend(), ParsedSpend::squad),
                distinctSpendValues(data.spend(), ParsedSpend::territory),
                distinctSpendValues(data.spend(), ParsedSpend::fot),
                groups, rows);
    }

    public ExpenseReportDto report(Integer year, Integer month, boolean ytd) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        Dataset data = scopedDataset(dataset(), access);
        LocalDate latest = data.latestSpendDate();
        int resolvedYear = year != null ? year : (latest == null ? LocalDate.now().getYear() : latest.getYear());
        int resolvedMonth = month != null ? month : (latest == null ? LocalDate.now().getMonthValue() : latest.getMonthValue());
        if (resolvedMonth < 1 || resolvedMonth > 12) {
            throw new InvalidFilterException("month must be between 1 and 12.");
        }
        String key = "expense-report-v2|" + access.cacheKey()
                + "|" + resolvedYear + "|" + resolvedMonth + "|" + ytd;
        return snapshotCache.get(
                key,
                reportType,
                () -> buildReport(data, resolvedYear, resolvedMonth, ytd),
                false);
    }

    private ExpenseReportDto buildReport(
            Dataset data, int year, int month, boolean ytd) {
        List<ParsedSpend> rows = data.spend().stream()
                .filter(row -> row.reportYear() == year)
                .filter(row -> ytd || row.reportMonth() == month)
                .filter(row -> row.amount() > 0)
                .toList();

        Map<String, BucketAccumulator> categories = new LinkedHashMap<>();
        Map<String, BucketAccumulator> segments = new LinkedHashMap<>();
        Map<String, BucketAccumulator> squads = new LinkedHashMap<>();
        Map<String, BucketAccumulator> territoryBuckets = new LinkedHashMap<>();
        Map<String, BucketAccumulator> particulars = new LinkedHashMap<>();
        Map<String, BucketAccumulator> vendors = new LinkedHashMap<>();
        Map<String, String> categoryLabels = new LinkedHashMap<>();
        double total = 0;
        for (ParsedSpend row : rows) {
            total += row.amount();
            String categoryKey = row.category().toUpperCase(Locale.ROOT);
            String categoryLabel = categoryLabels.computeIfAbsent(
                    categoryKey, ignored -> canonicalCategory(row.category()));
            categories.computeIfAbsent(categoryLabel, ignored -> new BucketAccumulator())
                    .add(row.amount());
            segments.computeIfAbsent(row.segment(), ignored -> new BucketAccumulator())
                    .add(row.amount());
            squads.computeIfAbsent(row.squad(), ignored -> new BucketAccumulator())
                    .add(row.amount());
            territoryBuckets.computeIfAbsent(row.territory(), ignored -> new BucketAccumulator())
                    .add(row.amount());
            particulars.computeIfAbsent(row.activity(), ignored -> new BucketAccumulator())
                    .add(row.amount());
            if (!isBlank(row.vendor()) && !"Unspecified".equalsIgnoreCase(row.vendor())) {
                vendors.computeIfAbsent(row.vendor(), ignored -> new BucketAccumulator())
                        .add(row.amount());
            }
        }
        String periodLabel = ytd
                ? "YTD " + year
                : Month.of(month).getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)
                        + " " + year;
        return new ExpenseReportDto(
                year,
                month,
                ytd,
                periodLabel,
                round(total),
                rows.size(),
                squads.size(),
                territoryBuckets.size(),
                allBuckets(categories),
                allBuckets(segments),
                allBuckets(squads),
                allBuckets(territoryBuckets),
                allBuckets(particulars),
                allBuckets(vendors));
    }

    private static String canonicalCategory(String label) {
        return switch (label.toUpperCase(Locale.ROOT)) {
            case "ACTIVITY" -> "Activity";
            case "MANPOWER" -> "Manpower";
            default -> label;
        };
    }

    private static List<ExpenseReportDto.Bucket> allBuckets(
            Map<String, BucketAccumulator> values) {
        return values.entrySet().stream()
                .sorted(Map.Entry.<String, BucketAccumulator>comparingByValue(
                                Comparator.comparingDouble(accumulator -> accumulator.amount))
                        .reversed()
                        .thenComparing(Map.Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER)))
                .map(entry -> new ExpenseReportDto.Bucket(
                        entry.getKey(),
                        round(entry.getValue().amount),
                        entry.getValue().count))
                .toList();
    }

    private ExpenseClaimDto toClaimDto(ParsedClaim claim) {
        return new ExpenseClaimDto(
                claim.id(), claim.userId(), claim.name(), claim.date(), claim.unit(),
                claim.squad(), claim.territory(), claim.activity(), claim.type(),
                round(claim.amount()), claim.statusKey(), claim.statusLabel(),
                claim.remarks(), claim.receipts(), claim.approvalHistory());
    }

    private static ExpenseAnalyticsDto.SpendLine toSpendLine(ParsedSpend row) {
        return new ExpenseAnalyticsDto.SpendLine(
                row.date(), row.category(), row.segment(), row.unit(), row.squad(),
                row.territory(), row.fot(), row.activity(), row.product(), row.crop(),
                row.vendor(), round(row.amount()));
    }

    private static List<String> distinctSpendValues(
            List<ParsedSpend> rows,
            java.util.function.Function<ParsedSpend, String> selector) {
        return rows.stream()
                .map(selector)
                .filter(value -> !isBlank(value) && !"Unassigned".equalsIgnoreCase(value))
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .limit(500)
                .toList();
    }

    private static boolean matches(String actual, String filter) {
        return isBlank(filter) || actual.equalsIgnoreCase(filter.trim());
    }

    private static boolean containsAny(String needle, String... values) {
        for (String value : values) {
            if (value != null && value.toLowerCase(Locale.ROOT).contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private Range resolveRange(LocalDate startDate, LocalDate endDate, Dataset data) {
        if (startDate == null && endDate == null) {
            LocalDate latest = later(data.latestClaimDate(), data.latestSpendDate());
            if (latest == null) {
                return new Range(null, null);
            }
            return new Range(LocalDate.of(latest.getYear(), 1, 1), latest);
        }

        LocalDate start = startDate;
        LocalDate end = endDate;
        if (start == null) {
            start = end;
        }
        if (end == null) {
            end = start;
        }
        if (start.isAfter(end)) {
            throw new InvalidFilterException("startDate must be on or before endDate.");
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_RANGE_DAYS) {
            throw new InvalidFilterException(
                    "The expense range cannot be longer than " + MAX_RANGE_DAYS + " days.");
        }
        return new Range(start, end);
    }

    private ExpenseDashboardDto buildDashboard(Dataset data, LocalDate start, LocalDate end) {
        List<ParsedClaim> claims = data.claims().stream()
                .filter(claim -> !claim.date().isBefore(start) && !claim.date().isAfter(end))
                .toList();
        List<ParsedSpend> spendRows = data.spend().stream()
                .filter(row -> !row.date().isBefore(start) && !row.date().isAfter(end))
                .toList();

        long claimCount = 0;
        double claimTotal = 0;
        long pendingCount = 0;
        double pending = 0;
        long approvedCount = 0;
        double approved = 0;
        long rejectedCount = 0;
        double rejected = 0;
        Set<String> activeSpenders = new HashSet<>();
        Map<String, StatusAccumulator> statusMap = new LinkedHashMap<>();
        Map<String, SpenderAccumulator> spenderMap = new LinkedHashMap<>();

        for (ParsedClaim claim : claims) {
            claimCount++;
            claimTotal += claim.amount();
            if (!isBlank(claim.userId())) {
                activeSpenders.add(claim.userId().toLowerCase(Locale.ROOT));
            }

            statusMap.computeIfAbsent(claim.statusKey(), ignored -> new StatusAccumulator())
                    .add(claim.amount());

            switch (claim.statusCode()) {
                case 3 -> {
                    approvedCount++;
                    approved += claim.amount();
                }
                case 0, 1, 2 -> {
                    pendingCount++;
                    pending += claim.amount();
                }
                default -> {
                    rejectedCount++;
                    rejected += claim.amount();
                }
            }

            spenderMap.computeIfAbsent(claim.userId(), ignored -> new SpenderAccumulator(
                            claim.userId(), claim.name(), claim.territory()))
                    .add(claim.amount(), claim.name(), claim.territory());
        }

        double spendTotal = 0;
        long spendLineCount = 0;
        Set<String> spendCategories = new HashSet<>();
        Set<String> spendSegments = new HashSet<>();
        Set<String> spendTerritories = new HashSet<>();
        Map<String, BucketAccumulator> categoryMap = new LinkedHashMap<>();
        Map<String, BucketAccumulator> activityMap = new LinkedHashMap<>();
        Map<String, BucketAccumulator> productMap = new LinkedHashMap<>();
        Map<String, BucketAccumulator> cropMap = new LinkedHashMap<>();
        Map<String, BucketAccumulator> segmentMap = new LinkedHashMap<>();
        Map<String, BucketAccumulator> territoryMap = new LinkedHashMap<>();
        Map<String, Map<String, BucketAccumulator>> activityByTerritory = new LinkedHashMap<>();

        for (ParsedSpend row : spendRows) {
            if (row.amount() <= 0) {
                continue;
            }
            spendLineCount++;
            spendTotal += row.amount();
            spendCategories.add(row.category());
            spendSegments.add(row.segment());
            spendTerritories.add(row.territory());
            String activityLabel = firstNonBlank(row.activity(), row.category(), "Unspecified");
            String productLabel = firstNonBlank(row.product(), "No product linked");
            String cropLabel = firstNonBlank(row.crop(), "No crop linked");
            categoryMap.computeIfAbsent(row.category(), ignored -> new BucketAccumulator())
                    .add(row.amount());
            activityMap.computeIfAbsent(activityLabel, ignored -> new BucketAccumulator())
                    .add(row.amount());
            productMap.computeIfAbsent(productLabel, ignored -> new BucketAccumulator())
                    .add(row.amount());
            cropMap.computeIfAbsent(cropLabel, ignored -> new BucketAccumulator())
                    .add(row.amount());
            segmentMap.computeIfAbsent(row.segment(), ignored -> new BucketAccumulator())
                    .add(row.amount());
            territoryMap.computeIfAbsent(row.territory(), ignored -> new BucketAccumulator())
                    .add(row.amount());
            activityByTerritory
                    .computeIfAbsent(row.territory(), ignored -> new LinkedHashMap<>())
                    .computeIfAbsent(activityLabel, ignored -> new BucketAccumulator())
                    .add(row.amount());
        }

        Map<String, MonthAccumulator> monthMap = new TreeMap<>();
        YearMonth cursor = YearMonth.from(start);
        YearMonth last = YearMonth.from(end);
        while (!cursor.isAfter(last)) {
            monthMap.put(cursor.toString(), new MonthAccumulator());
            cursor = cursor.plusMonths(1);
        }
        for (ParsedClaim claim : claims) {
            monthMap.computeIfAbsent(YearMonth.from(claim.date()).toString(),
                            ignored -> new MonthAccumulator())
                    .addClaim(claim.amount());
        }
        for (ParsedSpend row : spendRows) {
            if (row.amount() <= 0) {
                continue;
            }
            monthMap.computeIfAbsent(YearMonth.from(row.date()).toString(),
                            ignored -> new MonthAccumulator())
                    .addSpend(row.amount());
        }

        List<ExpenseDashboardDto.MonthPoint> monthlyTrend = monthMap.entrySet().stream()
                .map(entry -> new ExpenseDashboardDto.MonthPoint(
                        entry.getKey(),
                        round(entry.getValue().spend),
                        round(entry.getValue().claims),
                        entry.getValue().claimCount))
                .toList();

        List<ExpenseDashboardDto.StatusBucket> statuses = List.of(
                statusBucket("pending_submission", "Pending submission",
                        statusMap.get("pending_submission")),
                statusBucket("submitted", "Submitted", statusMap.get("submitted")),
                statusBucket("ops", "Ops manager approved", statusMap.get("ops")),
                statusBucket("finance", "Finance approved", statusMap.get("finance")),
                statusBucket("rejected", "Rejected", statusMap.get("rejected")));

        List<String> activityTerritoryColumns = activityMap.entrySet().stream()
                .sorted(Map.Entry.<String, BucketAccumulator>comparingByValue(
                                Comparator.comparingDouble(accumulator -> accumulator.amount))
                        .reversed())
                .limit(6)
                .map(Map.Entry::getKey)
                .toList();
        List<ExpenseDashboardDto.ActivityTerritoryRow> activityTerritoryRows =
                activityByTerritory.entrySet().stream()
                        .map(entry -> {
                            double total = entry.getValue().values().stream()
                                    .mapToDouble(accumulator -> accumulator.amount).sum();
                            long count = entry.getValue().values().stream()
                                    .mapToLong(accumulator -> accumulator.count).sum();
                            List<ExpenseDashboardDto.Bucket> cells = activityTerritoryColumns.stream()
                                    .map(label -> {
                                        BucketAccumulator cell = entry.getValue().get(label);
                                        return cell == null
                                                ? new ExpenseDashboardDto.Bucket(label, 0, 0)
                                                : new ExpenseDashboardDto.Bucket(
                                                        label, round(cell.amount), cell.count);
                                    })
                                    .toList();
                            return new ExpenseDashboardDto.ActivityTerritoryRow(
                                    entry.getKey(), round(total), count, cells);
                        })
                        .sorted(Comparator.comparingDouble(
                                ExpenseDashboardDto.ActivityTerritoryRow::total).reversed())
                        .limit(12)
                        .toList();

        List<ExpenseDashboardDto.Spender> topSpenders = spenderMap.values().stream()
                .filter(spender -> spender.amount > 0)
                .sorted(Comparator.comparingDouble(SpenderAccumulator::amount).reversed()
                        .thenComparing(spender -> spender.name, String.CASE_INSENSITIVE_ORDER))
                .limit(5)
                .map(spender -> new ExpenseDashboardDto.Spender(
                        spender.userId,
                        spender.name,
                        spender.territory,
                        round(spender.amount),
                        spender.count))
                .toList();

        List<ExpenseDashboardDto.ClaimRow> recentClaims = claims.stream()
                .sorted(Comparator.comparing(ParsedClaim::date).reversed()
                        .thenComparing(ParsedClaim::id,
                                Comparator.nullsLast(String::compareToIgnoreCase)))
                .limit(8)
                .map(claim -> new ExpenseDashboardDto.ClaimRow(
                        claim.id(),
                        claim.userId(),
                        claim.name(),
                        claim.date(),
                        claim.type(),
                        round(claim.amount()),
                        claim.statusKey(),
                        claim.statusLabel()))
                .toList();

        ExpenseDashboardDto.ClaimSummary claimSummary = new ExpenseDashboardDto.ClaimSummary(
                claimCount,
                round(claimTotal),
                pendingCount,
                round(pending),
                approvedCount,
                round(approved),
                rejectedCount,
                round(rejected),
                claimCount == 0 ? 0 : round(claimTotal / claimCount),
                activeSpenders.size());

        ExpenseDashboardDto.SpendSummary spendSummary = new ExpenseDashboardDto.SpendSummary(
                round(spendTotal),
                spendLineCount,
                spendCategories.size(),
                spendSegments.size(),
                spendTerritories.size(),
                spendLineCount == 0 ? 0 : round(spendTotal / spendLineCount));

        return new ExpenseDashboardDto(
                start,
                end,
                data.earliestClaimDate(),
                data.latestClaimDate(),
                data.earliestSpendDate(),
                data.latestSpendDate(),
                claimSummary,
                spendSummary,
                monthlyTrend,
                topBuckets(categoryMap, 7, "Other categories"),
                topBuckets(activityMap, 7, "Other activities"),
                topBuckets(productMap, 6, "Other products"),
                topBuckets(cropMap, 6, "Other crops"),
                topBuckets(segmentMap, 6, "Other segments"),
                topBuckets(territoryMap, 5, "Other territories"),
                activityTerritoryColumns,
                activityTerritoryRows,
                statuses,
                topSpenders,
                recentClaims);
    }

    private static ExpenseDashboardDto.StatusBucket statusBucket(
            String key, String label, StatusAccumulator accumulator) {
        return accumulator == null
                ? new ExpenseDashboardDto.StatusBucket(key, label, 0, 0)
                : new ExpenseDashboardDto.StatusBucket(
                        key, label, accumulator.count, round(accumulator.amount));
    }

    private static List<ExpenseDashboardDto.Bucket> topBuckets(
            Map<String, BucketAccumulator> values, int limit, String otherLabel) {
        List<Map.Entry<String, BucketAccumulator>> sorted = values.entrySet().stream()
                .sorted(Map.Entry.<String, BucketAccumulator>comparingByValue(
                                Comparator.comparingDouble(accumulator -> accumulator.amount))
                        .reversed()
                        .thenComparing(Map.Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER)))
                .toList();

        List<ExpenseDashboardDto.Bucket> result = new ArrayList<>();
        for (int index = 0; index < Math.min(limit, sorted.size()); index++) {
            Map.Entry<String, BucketAccumulator> entry = sorted.get(index);
            result.add(new ExpenseDashboardDto.Bucket(
                    entry.getKey(),
                    round(entry.getValue().amount),
                    entry.getValue().count));
        }
        if (sorted.size() > limit) {
            double otherAmount = 0;
            long otherCount = 0;
            for (int index = limit; index < sorted.size(); index++) {
                BucketAccumulator accumulator = sorted.get(index).getValue();
                otherAmount += accumulator.amount;
                otherCount += accumulator.count;
            }
            result.add(new ExpenseDashboardDto.Bucket(otherLabel, round(otherAmount), otherCount));
        }
        return result;
    }

    private ExpenseDashboardDto emptyDashboard(Dataset data) {
        return new ExpenseDashboardDto(
                null, null,
                data.earliestClaimDate(), data.latestClaimDate(),
                data.earliestSpendDate(), data.latestSpendDate(),
                new ExpenseDashboardDto.ClaimSummary(0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
                new ExpenseDashboardDto.SpendSummary(0, 0, 0, 0, 0, 0),
                List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(
                        new ExpenseDashboardDto.StatusBucket(
                                "pending_submission", "Pending submission", 0, 0),
                        new ExpenseDashboardDto.StatusBucket("submitted", "Submitted", 0, 0),
                        new ExpenseDashboardDto.StatusBucket(
                                "ops", "Ops manager approved", 0, 0),
                        new ExpenseDashboardDto.StatusBucket("finance", "Finance approved", 0, 0),
                        new ExpenseDashboardDto.StatusBucket("rejected", "Rejected", 0, 0)),
                List.of(), List.of());
    }

    private Dataset dataset() {
        Dataset current = dataset;
        long now = System.currentTimeMillis();
        if (current != null && now - datasetLoadedAt < DATASET_TTL_MILLIS) {
            return current;
        }
        synchronized (this) {
            current = dataset;
            now = System.currentTimeMillis();
            if (current != null && now - datasetLoadedAt < DATASET_TTL_MILLIS) {
                return current;
            }
            long startedAt = System.nanoTime();
            Dataset loaded = loadDataset();
            dataset = loaded;
            datasetLoadedAt = System.currentTimeMillis();
            log.info("Expense dataset ready in {} ms ({} claims, {} spend rows)",
                    (System.nanoTime() - startedAt) / 1_000_000,
                    loaded.claims().size(),
                    loaded.spend().size());
            return loaded;
        }
    }

    private Dataset loadDataset() {
        List<ParsedClaim> claims = repository.findAllClaims().stream()
                .map(this::parseClaim)
                .filter(Objects::nonNull)
                .toList();
        List<ParsedSpend> spend = repository.findAllSpendRows().stream()
                .map(this::parseSpend)
                .filter(Objects::nonNull)
                .toList();
        return buildDataset(claims, spend);
    }

    private static Dataset scopedDataset(Dataset base, WorkspaceAccess access) {
        if (access.allEmployees()) {
            return base;
        }
        List<ParsedClaim> claims = base.claims().stream()
                .filter(claim -> access.canView(claim.userId()))
                .toList();
        // dbo.ExpenseTracker rows carry only geographic/team fields, not an
        // employee identifier, so non-admin scopes cannot safely attribute
        // them and fail closed instead of exposing company-wide spend.
        return buildDataset(claims, List.of());
    }

    private static Dataset buildDataset(List<ParsedClaim> claims, List<ParsedSpend> spend) {
        LocalDate earliestClaim = claims.stream().map(ParsedClaim::date)
                .min(Comparator.naturalOrder()).orElse(null);
        LocalDate latestClaim = claims.stream().map(ParsedClaim::date)
                .max(Comparator.naturalOrder()).orElse(null);
        LocalDate earliestSpend = spend.stream().map(ParsedSpend::date)
                .min(Comparator.naturalOrder()).orElse(null);
        LocalDate latestSpend = spend.stream().map(ParsedSpend::date)
                .max(Comparator.naturalOrder()).orElse(null);
        return new Dataset(
                List.copyOf(claims),
                List.copyOf(spend),
                earliestClaim,
                latestClaim,
                earliestSpend,
                latestSpend);
    }

    private ParsedClaim parseClaim(ExpenseQueryRepository.ClaimRecord record) {
        LocalDate date = parseDate(record.claimedOn());
        if (date == null) {
            return null;
        }
        ExpenseParse expense = parseExpenseList(record.expenseList());
        double totalAmount = parseDouble(record.totalAmount());
        double correctedAmount = parseDouble(record.correctedAmount());
        double amount = expense.amount() > 0
                ? expense.amount()
                : Math.max(totalAmount, correctedAmount);
        String userId = trimToNull(record.userId());
        String name = firstNonBlank(record.firstName(), userId, "Unknown employee");
        String unit = firstNonBlank(record.l2Name(), "Unassigned");
        String squad = firstNonBlank(record.l3Name(), "Unassigned");
        String territory = firstNonBlank(record.l4Name(), record.l3Name(), "Unassigned");
        String activityFromDetails = readJsonText(record.activityDetails(), "GeneralActivityValue");
        String activity = firstNonBlank(
                activityFromDetails, record.generalActivityValue(), record.activityValue(), record.activity(),
                "Unspecified activity");
        String type = "Unspecified".equals(expense.type())
                ? firstNonBlank(record.expenseType(), expense.type())
                : expense.type();
        List<String> receipts = new ArrayList<>(expense.receipts());
        addReceipt(receipts, record.expenseProof1());
        addReceipt(receipts, record.expenseProof2());
        addReceipt(receipts, record.totalBillProof1());
        addReceipt(receipts, record.totalBillProof2());
        addReceipt(receipts, record.totalBillProof3());
        int status = record.status();
        return new ParsedClaim(
                trimToNull(record.id()),
                userId,
                name,
                date,
                type,
                amount,
                status,
                statusKey(status),
                statusLabel(status),
                unit,
                squad,
                territory,
                firstNonBlank(record.l4Name(), record.l3Name(), "Unassigned"),
                activity,
                trimToNull(record.remarks()),
                List.copyOf(receipts),
                parseApprovalHistory(record.approvalHistory()));
    }

    private ParsedSpend parseSpend(ExpenseQueryRepository.SpendRecord record) {
        LocalDate date = parseDate(record.expenseDate());
        Integer reportMonth = parseReportMonth(record.month());
        Integer reportYear = parseReportYear(record.year());
        if (reportYear == null) {
            reportYear = parseReportYear(record.month());
        }
        if (date == null) {
            if (reportMonth == null || reportYear == null) {
                return null;
            }
            date = LocalDate.of(reportYear, reportMonth, 1);
        }
        int effectiveMonth = reportMonth == null ? date.getMonthValue() : reportMonth;
        int effectiveYear = reportYear == null ? date.getYear() : reportYear;
        return new ParsedSpend(
                date,
                effectiveYear,
                effectiveMonth,
                firstNonBlank(record.category(), "Unspecified"),
                firstNonBlank(record.segment(), "Unspecified"),
                firstNonBlank(record.l2Name(), "Unassigned"),
                firstNonBlank(record.l3Name(), "Unassigned"),
                firstNonBlank(record.l4Name(), "Unassigned"),
                firstNonBlank(record.l5Name(), "Unassigned"),
                firstNonBlank(record.particular(), record.category(), "Unspecified"),
                trimToNull(record.particular()),
                trimToNull(record.productName()),
                trimToNull(record.cropName()),
                firstNonBlank(record.vendor(), "Unspecified"),
                parseDouble(record.amountText()));
    }

    private static Integer parseReportMonth(String value) {
        String text = trimToNull(value);
        if (text == null) {
            return null;
        }
        try {
            int number = Integer.parseInt(text);
            return number >= 1 && number <= 12 ? number : null;
        } catch (NumberFormatException ignored) {
            String normalized = text.toLowerCase(Locale.ROOT);
            for (Month month : Month.values()) {
                if (normalized.startsWith(month.name().substring(0, 3).toLowerCase(Locale.ROOT))) {
                    return month.getValue();
                }
            }
            return null;
        }
    }

    private static Integer parseReportYear(String value) {
        String text = trimToNull(value);
        if (text == null) {
            return null;
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(?:19|20)\\d{2}")
                .matcher(text);
        if (!matcher.find()) {
            return null;
        }
        try {
            return Integer.parseInt(matcher.group());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private ExpenseParse parseExpenseList(String expenseList) {
        double amount = 0;
        String type = null;
        int items = 0;
        List<String> receipts = new ArrayList<>();
        if (!isBlank(expenseList)) {
            try {
                JsonNode root = objectMapper.readTree(expenseList);
                if (root != null && root.isArray()) {
                    for (JsonNode item : root) {
                        items++;
                        amount += numberValue(item.get("ExpenseAmount"));
                        if (type == null) {
                            type = expenseType(item.get("ExpenseType"));
                        }
                        addReceipt(receipts, item.path("ExpenseProof1").asText(null));
                        addReceipt(receipts, item.path("ExpenseProof2").asText(null));
                    }
                }
            } catch (Exception ex) {
                log.debug("Could not parse an expense list: {}", ex.getMessage());
            }
        }
        if (type == null) {
            type = "Unspecified";
        } else if (items > 1) {
            type = type + " +" + (items - 1);
        }
        return new ExpenseParse(amount, type, List.copyOf(receipts));
    }

    private String readJsonText(String json, String field) {
        if (isBlank(json)) {
            return null;
        }
        try {
            return trimToNull(objectMapper.readTree(json).path(field).asText(null));
        } catch (Exception ignored) {
            return null;
        }
    }

    private List<ExpenseClaimDto.ApprovalStep> parseApprovalHistory(String history) {
        if (isBlank(history)) {
            return List.of();
        }
        try {
            JsonNode rows = objectMapper.readTree(history);
            if (rows == null || !rows.isArray()) {
                return List.of();
            }
            List<ExpenseClaimDto.ApprovalStep> result = new ArrayList<>();
            for (JsonNode row : rows) {
                int code = row.path("ExpenseApprovalstatus").asInt(-1);
                result.add(new ExpenseClaimDto.ApprovalStep(
                        code < 0 ? "Status unavailable" : statusLabel(code),
                        firstNonBlank(row.path("ApprovedBy").asText(null), "Not recorded"),
                        parseDate(row.path("ApprovedDate").asText(null)),
                        trimToNull(row.path("ApprovalRemarks").asText(null))));
            }
            return List.copyOf(result);
        } catch (Exception ex) {
            log.debug("Could not parse an expense approval history: {}", ex.getMessage());
            return List.of();
        }
    }

    private static void addReceipt(List<String> receipts, String candidate) {
        String url = trimToNull(candidate);
        if (url != null
                && isSupportedReceiptUrl(url)
                && !receipts.contains(url)) {
            receipts.add(url);
        }
    }

    private static boolean isSupportedReceiptUrl(String url) {
        if (url.startsWith("https://") || url.startsWith("http://")) {
            return true;
        }
        // Mobile uploads store root-relative API paths such as
        // /api/mobile/workspace/expenses/proofs/<file>. Reject protocol-relative
        // URLs (//host/...) so only same-origin paths are accepted.
        return url.startsWith("/") && !url.startsWith("//");
    }

    private double numberValue(JsonNode node) {
        if (node == null || node.isNull()) {
            return 0;
        }
        if (node.isNumber()) {
            return node.asDouble();
        }
        return parseDouble(node.asText());
    }

    private String expenseType(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isObject()) {
            String english = trimToNull(node.path("en").asText(null));
            if (english != null) {
                return english;
            }
            return trimToNull(node.path("ExpenseType").asText(null));
        }
        return trimToNull(node.asText(null));
    }

    private LocalDate parseDate(String value) {
        String raw = trimToNull(value);
        if (raw == null) {
            return null;
        }
        String normalized = raw.replace(' ', 'T')
                .replaceFirst("([+-]\\d{2})(\\d{2})$", "$1:$2");
        try {
            return OffsetDateTime.parse(normalized)
                    .atZoneSameInstant(DISPLAY_ZONE)
                    .toLocalDate();
        } catch (DateTimeParseException ignored) {
            // Fall through to offset-free and date-only values.
        }
        try {
            return LocalDateTime.parse(normalized)
                    .atOffset(ZoneOffset.UTC)
                    .atZoneSameInstant(DISPLAY_ZONE)
                    .toLocalDate();
        } catch (DateTimeParseException ignored) {
            // Fall through to a plain ISO date.
        }
        try {
            return LocalDate.parse(normalized.substring(0, Math.min(10, normalized.length())));
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private static String statusKey(int status) {
        return switch (status) {
            case 0 -> "pending_submission";
            case 1 -> "submitted";
            case 2 -> "ops";
            case 3 -> "finance";
            default -> "rejected";
        };
    }

    private static String statusLabel(int status) {
        return switch (status) {
            case 0 -> "Pending submission";
            case 1 -> "Submitted";
            case 2 -> "Ops manager approved";
            case 3 -> "Finance approved";
            default -> "Rejected";
        };
    }

    private static double parseDouble(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return 0;
        }
        try {
            return Double.parseDouble(trimmed);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            String trimmed = trimToNull(value);
            if (trimmed != null) {
                return trimmed;
            }
        }
        return null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static LocalDate later(LocalDate first, LocalDate second) {
        if (first == null) {
            return second;
        }
        if (second == null) {
            return first;
        }
        return first.isAfter(second) ? first : second;
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private record Range(LocalDate start, LocalDate end) {
    }

    private record Dataset(
            List<ParsedClaim> claims,
            List<ParsedSpend> spend,
            LocalDate earliestClaimDate,
            LocalDate latestClaimDate,
            LocalDate earliestSpendDate,
            LocalDate latestSpendDate) {
    }

    private record ParsedClaim(
            String id,
            String userId,
            String name,
            LocalDate date,
            String type,
            double amount,
            int statusCode,
            String statusKey,
            String statusLabel,
            String unit,
            String squad,
            String territory,
            String fot,
            String activity,
            String remarks,
            List<String> receipts,
            List<ExpenseClaimDto.ApprovalStep> approvalHistory) {
    }

    private record ParsedSpend(
            LocalDate date,
            int reportYear,
            int reportMonth,
            String category,
            String segment,
            String unit,
            String squad,
            String territory,
            String fot,
            String activity,
            String description,
            String product,
            String crop,
            String vendor,
            double amount) {
    }

    private record ExpenseParse(double amount, String type, List<String> receipts) {
    }

    private static final class StatusAccumulator {
        private long count;
        private double amount;

        private void add(double value) {
            count++;
            amount += value;
        }
    }

    private static final class BucketAccumulator {
        private long count;
        private double amount;

        private void add(double value) {
            count++;
            amount += value;
        }
    }

    private static final class MonthAccumulator {
        private double spend;
        private double claims;
        private long claimCount;

        private void addSpend(double value) {
            spend += value;
        }

        private void addClaim(double value) {
            claims += value;
            claimCount++;
        }
    }

    private static final class SpenderAccumulator {
        private final String userId;
        private String name;
        private String territory;
        private double amount;
        private long count;

        private SpenderAccumulator(String userId, String name, String territory) {
            this.userId = userId;
            this.name = name;
            this.territory = territory;
        }

        private void add(double value, String candidateName, String candidateTerritory) {
            amount += value;
            count++;
            if (isBlank(name) || "Unknown employee".equalsIgnoreCase(name)) {
                name = candidateName;
            }
            if (isBlank(territory) || "Unassigned".equalsIgnoreCase(territory)) {
                territory = candidateTerritory;
            }
        }

        private double amount() {
            return amount;
        }
    }
}
