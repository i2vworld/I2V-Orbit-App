package com.attendance.management.service;

import com.attendance.management.dto.ExpenseTransactionDto;
import com.attendance.management.dto.ExpenseWalletAnalyticsDto;
import com.attendance.management.dto.ExpenseWalletsDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.ExpenseQueryRepository;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceAccessContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Read-only wallet, funding and card-spend views. */
@Service
@Transactional(readOnly = true)
public class ExpenseOperationsService {

    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Kolkata");
    private static final long DATASET_TTL_MILLIS = 5L * 60 * 1000;
    private static final int MAX_PAGE_SIZE = 100;
    private static final long MAX_RANGE_DAYS = 731;

    private final ExpenseQueryRepository repository;
    private final ObjectMapper objectMapper;
    private volatile WalletDataset dataset;
    private volatile long datasetLoadedAt;

    public ExpenseOperationsService(
            ExpenseQueryRepository repository,
            ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public ExpenseWalletsDto wallets(LocalDate startDate, LocalDate endDate) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        WalletDataset data = dataset();
        Range range = resolveRange(startDate, endDate, data, access);
        Map<String, WalletState> byEmployee = new LinkedHashMap<>();

        for (ExpenseQueryRepository.FundingRecord record : data.funding()) {
            LocalDate date = parseDate(record.timestamp());
            if (date == null || !hasKnownRole(data, record.employeeId())
                    || !visible(access, record.employeeId())) {
                continue;
            }
            WalletState state = state(byEmployee, record.employeeId(), record.employeeName());
            state.updateIdentity(
                    record.employeeId(), record.employeeName(), record.employeePhone(),
                    record.unit(), record.squad(), record.territory());
            double amount = parseAmount(record.amountText());
            boolean deposit = "virtual_account.transfer.out".equalsIgnoreCase(record.eventType());
            boolean pulledBack = "virtual_account.transfer.in".equalsIgnoreCase(record.eventType())
                    && !isCustomerTransfer(record.transactionId());
            if (date.isBefore(range.start())) {
                if (deposit) {
                    state.opening += amount;
                } else if (pulledBack) {
                    state.opening -= amount;
                }
            } else if (!date.isAfter(range.end())) {
                if (deposit) {
                    state.deposits += amount;
                } else if (pulledBack) {
                    state.pulledBack += amount;
                }
            }
        }
        for (ExpenseQueryRepository.WalletTransactionRecord record : data.transactions()) {
            LocalDate date = parseDate(record.timestamp());
            if (date == null || !hasKnownRole(data, record.employeeId())
                    || !visible(access, record.employeeId())) {
                continue;
            }
            WalletState state = state(byEmployee, record.employeeId(), record.employeeName());
            state.updateIdentity(
                    record.employeeId(), record.employeeName(), record.employeePhone(),
                    record.unit(), record.squadGeo(), record.territoryGeo());
            double amount = parseAmount(record.amountText());
            if (date.isBefore(range.start())) {
                state.opening -= amount;
            } else if (!date.isAfter(range.end())) {
                state.spent += amount;
                state.spendCount++;
            }
        }

        List<ExpenseQueryRepository.AdvanceRecord> advances = data.advances().stream()
                .filter(record -> {
                    LocalDate date = parseDate(record.date());
                    return date != null
                            && hasKnownRole(data, record.employeeId())
                            && visible(access, record.employeeId())
                            && !date.isBefore(range.start())
                            && !date.isAfter(range.end());
                })
                .toList();
        long issuedCount = 0;
        double issuedAmount = 0;
        double adjustmentAmount = 0;
        List<ExpenseWalletsDto.Advance> recentAdvances = new ArrayList<>();
        for (ExpenseQueryRepository.AdvanceRecord advance : advances) {
            double amount = parseAmount(advance.amountText());
            if ("0".equals(trim(advance.type()))) {
                issuedCount++;
                issuedAmount += amount;
            } else {
                adjustmentAmount += amount;
            }
            if (recentAdvances.size() < 25) {
                recentAdvances.add(new ExpenseWalletsDto.Advance(
                        trim(advance.employeeId()),
                        firstNonBlank(advance.employeeName(), advance.employeeId(), "Unknown employee"),
                        parseDate(advance.date()),
                        round(amount),
                        "0".equals(trim(advance.type())) ? "Issued" : "Type " + trim(advance.type()),
                        trim(advance.unit()),
                        trim(advance.squad()),
                        trim(advance.territory()),
                        trim(advance.fot())));
            }
        }

        List<ExpenseWalletsDto.Wallet> wallets = byEmployee.values().stream()
                .filter(state -> state.spendCount > 0 || state.deposits > 0
                        || state.pulledBack > 0 || state.opening != 0)
                .map(WalletState::toDto)
                .sorted(Comparator.comparingDouble(ExpenseWalletsDto.Wallet::closingBalance)
                        .reversed()
                        .thenComparing(ExpenseWalletsDto.Wallet::employeeName,
                                String.CASE_INSENSITIVE_ORDER))
                .toList();

        double opening = wallets.stream().mapToDouble(ExpenseWalletsDto.Wallet::openingBalance).sum();
        double deposits = wallets.stream().mapToDouble(ExpenseWalletsDto.Wallet::deposits).sum();
        double pulledBack = wallets.stream().mapToDouble(ExpenseWalletsDto.Wallet::pulledBack).sum();
        double spent = wallets.stream().mapToDouble(ExpenseWalletsDto.Wallet::spent).sum();
        double closing = wallets.stream().mapToDouble(ExpenseWalletsDto.Wallet::closingBalance).sum();

        return new ExpenseWalletsDto(
                range.start(),
                range.end(),
                new ExpenseWalletsDto.Summary(
                        wallets.size(), round(opening), round(deposits), round(pulledBack),
                        round(spent), round(closing), issuedCount, round(issuedAmount),
                        round(adjustmentAmount)),
                wallets,
                List.copyOf(recentAdvances));
    }

    public ExpenseWalletAnalyticsDto walletAnalytics(LocalDate startDate, LocalDate endDate) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        WalletDataset data = dataset();
        Range range = resolveRange(startDate, endDate, data, access);
        List<ExpenseTransactionDto> rows = data.transactions().stream()
                .filter(record -> hasKnownRole(data, record.employeeId()))
                .filter(record -> visible(access, record.employeeId()))
                .map(this::toTransaction)
                .filter(row -> row.date() != null
                        && !row.date().isBefore(range.start())
                        && !row.date().isAfter(range.end()))
                .toList();

        Map<String, ExpenseWalletAnalyticsDto.Bucket> categories = new LinkedHashMap<>();
        Map<String, ExpenseWalletAnalyticsDto.Bucket> activities = new LinkedHashMap<>();
        Map<String, ExpenseWalletAnalyticsDto.Bucket> products = new LinkedHashMap<>();
        Map<String, ExpenseWalletAnalyticsDto.Bucket> crops = new LinkedHashMap<>();
        Map<String, ExpenseWalletAnalyticsDto.Bucket> squads = new LinkedHashMap<>();
        Map<String, ExpenseWalletAnalyticsDto.Bucket> territories = new LinkedHashMap<>();
        Map<String, Map<String, ExpenseWalletAnalyticsDto.Bucket>> activityByTerritory =
                new LinkedHashMap<>();
        Map<String, ExpenseWalletAnalyticsDto.Spender> employees = new LinkedHashMap<>();
        Map<Integer, StatusAccumulator> statusMap = new LinkedHashMap<>();
        Map<LocalDate, DayAccumulator> trendMap = new java.util.TreeMap<>();
        Map<String, ExpenseWalletAnalyticsDto.Bucket> pendingCategories = new LinkedHashMap<>();
        Set<String> spenders = new java.util.LinkedHashSet<>();
        double totalSpent = 0;
        long untaggedCount = 0;
        double untaggedAmount = 0;
        long noReceiptCount = 0;
        double noReceiptAmount = 0;

        for (ExpenseTransactionDto row : rows) {
            totalSpent += row.amount();
            int status = row.splitStatus();
            statusMap.computeIfAbsent(status, ignored -> new StatusAccumulator())
                    .add(row.amount());
            trendMap.computeIfAbsent(row.date(), ignored -> new DayAccumulator())
                    .add(status, row.amount());
            if (status == 0) {
                addBucket(pendingCategories, firstNonBlank(row.expenseType(), "Other"), row.amount());
            }
            String txnId = trim(row.transactionId());
            if (txnId == null || !data.mappedTransactions().contains(txnId)) {
                untaggedCount++;
                untaggedAmount += row.amount();
            }
            if (row.attachments() == null || row.attachments().isEmpty()) {
                noReceiptCount++;
                noReceiptAmount += row.amount();
            }
            if (row.employeeId() != null) {
                spenders.add(row.employeeId());
            }
            addBucket(categories, firstNonBlank(row.expenseType(), "Other"), row.amount());
            addBucket(activities, firstNonBlank(row.activity(), "Other"), row.amount());
            addBucket(products, firstNonBlank(row.product(), "Other"), row.amount());
            addBucket(crops, firstNonBlank(row.crop(), "Other"), row.amount());
            addBucket(squads, firstNonBlank(row.squad(), "Unassigned"), row.amount());
            addBucket(territories, firstNonBlank(row.territory(), "Unassigned"), row.amount());
            activityByTerritory
                    .computeIfAbsent(firstNonBlank(row.territory(), "Unassigned"),
                            ignored -> new LinkedHashMap<>())
                    .merge(firstNonBlank(row.activity(), "Other"),
                            new ExpenseWalletAnalyticsDto.Bucket(
                                    firstNonBlank(row.activity(), "Other"), row.amount(), 1),
                            ExpenseWalletServiceSupport::merge);
            employees.merge(
                    firstNonBlank(row.employeeId(), row.employeeName(), "unknown"),
                    new ExpenseWalletAnalyticsDto.Spender(
                            row.employeeId(),
                            firstNonBlank(row.employeeName(), row.employeeId(), "Unknown employee"),
                            firstNonBlank(row.territory(), "Unassigned"),
                            row.amount(),
                            1),
                    ExpenseWalletServiceSupport::mergeSpender);
        }

        List<String> activityColumns = activities.values().stream()
                .sorted(Comparator.comparingDouble(ExpenseWalletAnalyticsDto.Bucket::amount).reversed())
                .limit(6)
                .map(ExpenseWalletAnalyticsDto.Bucket::label)
                .toList();
        List<ExpenseWalletAnalyticsDto.ActivityTerritoryRow> matrix =
                activityByTerritory.entrySet().stream()
                        .map(entry -> {
                            double total = entry.getValue().values().stream()
                                    .mapToDouble(ExpenseWalletAnalyticsDto.Bucket::amount).sum();
                            long count = entry.getValue().values().stream()
                                    .mapToLong(ExpenseWalletAnalyticsDto.Bucket::count).sum();
                            List<ExpenseWalletAnalyticsDto.Bucket> cells = activityColumns.stream()
                                    .map(label -> entry.getValue().getOrDefault(
                                            label,
                                            new ExpenseWalletAnalyticsDto.Bucket(label, 0, 0)))
                                    .toList();
                            return new ExpenseWalletAnalyticsDto.ActivityTerritoryRow(
                                    entry.getKey(), round(total), count, cells);
                        })
                        .sorted(Comparator.comparingDouble(
                                ExpenseWalletAnalyticsDto.ActivityTerritoryRow::total).reversed())
                        .limit(12)
                        .toList();
        List<ExpenseWalletAnalyticsDto.Spender> topEmployees = employees.values().stream()
                .sorted(Comparator.comparingDouble(
                        ExpenseWalletAnalyticsDto.Spender::amount).reversed())
                .limit(8)
                .toList();
        List<ExpenseWalletAnalyticsDto.StatusBucket> statuses = List.of(
                statusBucket(0, "Pending", statusMap.get(0)),
                statusBucket(2, "Approved", statusMap.get(2)),
                statusBucket(3, "Rejected", statusMap.get(3)));
        List<ExpenseWalletAnalyticsDto.DayPoint> trend = trendMap.entrySet().stream()
                .map(entry -> new ExpenseWalletAnalyticsDto.DayPoint(
                        entry.getKey().toString(),
                        round(entry.getValue().pending),
                        round(entry.getValue().approved),
                        round(entry.getValue().rejected),
                        entry.getValue().count))
                .toList();

        return new ExpenseWalletAnalyticsDto(
                range.start(), range.end(), rows.size(), round(totalSpent),
                spenders.size(), spenders.size(),
                untaggedCount, round(untaggedAmount), noReceiptCount, round(noReceiptAmount),
                ranked(categories, 8, "Other categories"),
                ranked(activities, 8, "Other activities"),
                ranked(products, 6, "Other products"),
                ranked(crops, 6, "Other crops"),
                ranked(squads, 6, "Other squads"),
                ranked(territories, 8, "Other territories"),
                activityColumns, matrix, topEmployees,
                statuses, trend, ranked(pendingCategories, 5, "Other pending"));
    }

    private static ExpenseWalletAnalyticsDto.StatusBucket statusBucket(
            int status, String label, StatusAccumulator accumulator) {
        return accumulator == null
                ? new ExpenseWalletAnalyticsDto.StatusBucket(
                        Integer.toString(status), label, 0, 0)
                : new ExpenseWalletAnalyticsDto.StatusBucket(
                        Integer.toString(status), label,
                        accumulator.count, round(accumulator.amount));
    }

    private static void addBucket(
            Map<String, ExpenseWalletAnalyticsDto.Bucket> buckets,
            String label,
            double amount) {
        buckets.merge(label,
                new ExpenseWalletAnalyticsDto.Bucket(label, round(amount), 1),
                ExpenseWalletServiceSupport::merge);
    }

    private static List<ExpenseWalletAnalyticsDto.Bucket> ranked(
            Map<String, ExpenseWalletAnalyticsDto.Bucket> buckets,
            int limit,
            String otherLabel) {
        List<ExpenseWalletAnalyticsDto.Bucket> sorted = buckets.values().stream()
                .sorted(Comparator.comparingDouble(
                        ExpenseWalletAnalyticsDto.Bucket::amount).reversed())
                .toList();
        List<ExpenseWalletAnalyticsDto.Bucket> result = new ArrayList<>();
        for (int index = 0; index < Math.min(limit, sorted.size()); index++) {
            result.add(sorted.get(index));
        }
        if (sorted.size() > limit) {
            double amount = sorted.subList(limit, sorted.size()).stream()
                    .mapToDouble(ExpenseWalletAnalyticsDto.Bucket::amount).sum();
            long count = sorted.subList(limit, sorted.size()).stream()
                    .mapToLong(ExpenseWalletAnalyticsDto.Bucket::count).sum();
            result.add(new ExpenseWalletAnalyticsDto.Bucket(otherLabel, round(amount), count));
        }
        return result;
    }

    private static final class StatusAccumulator {
        private long count;
        private double amount;

        private void add(double value) {
            count++;
            amount += value;
        }
    }

    private static final class DayAccumulator {
        private double pending;
        private double approved;
        private double rejected;
        private long count;

        private void add(int status, double amount) {
            count++;
            if (status == 2) {
                approved += amount;
            } else if (status == 3) {
                rejected += amount;
            } else {
                pending += amount;
            }
        }
    }

    private static final class ExpenseWalletServiceSupport {
        private static ExpenseWalletAnalyticsDto.Bucket merge(
                ExpenseWalletAnalyticsDto.Bucket first,
                ExpenseWalletAnalyticsDto.Bucket second) {
            return new ExpenseWalletAnalyticsDto.Bucket(
                    first.label(), round(first.amount() + second.amount()),
                    first.count() + second.count());
        }

        private static ExpenseWalletAnalyticsDto.Spender mergeSpender(
                ExpenseWalletAnalyticsDto.Spender first,
                ExpenseWalletAnalyticsDto.Spender second) {
            return new ExpenseWalletAnalyticsDto.Spender(
                    first.employeeId(), first.name(), first.territory(),
                    round(first.amount() + second.amount()),
                    first.count() + second.count());
        }
    }

    public PageResponse<ExpenseTransactionDto> transactions(
            LocalDate startDate,
            LocalDate endDate,
            Integer splitStatus,
            String search,
            int page,
            int size) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        WalletDataset data = dataset();
        Range range = resolveRange(startDate, endDate, data, access);
        String needle = trim(search);
        if (needle != null) {
            needle = needle.toLowerCase(Locale.ROOT);
        }
        final String searchNeedle = needle;

        List<ExpenseTransactionDto> filtered = data.transactions().stream()
                .filter(record -> visible(access, record.employeeId()))
                .map(this::toTransaction)
                .filter(row -> row.date() != null
                        && !row.date().isBefore(range.start())
                        && !row.date().isAfter(range.end()))
                .filter(row -> splitStatus == null || row.splitStatus() == splitStatus)
                .filter(row -> searchNeedle == null || containsAny(searchNeedle,
                        row.employeeId(), row.employeeName(), row.merchant(), row.merchantUpi(),
                        row.expenseType(), row.activity(), row.product(), row.crop(), row.territory(),
                        row.transactionId(), row.location()))
                .sorted(Comparator.comparing(ExpenseTransactionDto::date).reversed()
                        .thenComparing(ExpenseTransactionDto::transactionId,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int from = Math.min(filtered.size(), safePage * safeSize);
        int to = Math.min(filtered.size(), from + safeSize);
        int totalPages = filtered.isEmpty() ? 0 : (filtered.size() + safeSize - 1) / safeSize;
        return new PageResponse<>(
                filtered.subList(from, to), safePage, safeSize, filtered.size(), totalPages,
                safePage == 0, safePage >= Math.max(totalPages - 1, 0));
    }

    private ExpenseTransactionDto toTransaction(
            ExpenseQueryRepository.WalletTransactionRecord row) {
        Map<String, String> custom = parseCustomFields(row.customFields());
        String activity = firstNonBlank(row.activity(), custom.get("Activity"), "Unassigned activity");
        String type = firstNonBlank(row.expenseType(), custom.get("Expense Types"), "Unspecified");
        String product = firstNonBlank(row.product(), custom.get("Product"));
        String crop = firstNonBlank(row.crop(), custom.get("CROP"));
        String squad = firstNonBlank(row.squad(), custom.get("Squad Name"), row.squadGeo());
        String territory = firstNonBlank(
                row.territory(), custom.get("Territory name"), row.territoryGeo());
        String fot = firstNonBlank(row.fot(), custom.get("FOT"));

        return new ExpenseTransactionDto(
                trim(row.id()),
                trim(row.transactionId()),
                trim(row.employeeId()),
                firstNonBlank(row.employeeName(), row.employeeId(), "Unknown employee"),
                trim(row.employeePhone()),
                parseDate(row.timestamp()),
                round(parseAmount(row.amountText())),
                firstNonBlank(row.currency(), "INR"),
                type,
                activity,
                product,
                crop,
                firstNonBlank(row.unit(), "Unassigned"),
                firstNonBlank(squad, "Unassigned"),
                firstNonBlank(territory, "Unassigned"),
                firstNonBlank(fot, "Unassigned"),
                firstNonBlank(row.merchantName(), "Merchant not supplied"),
                trim(row.merchantUpi()),
                trim(row.location()),
                trim(row.remarks()),
                row.splitStatus(),
                parseAttachments(row.attachments()));
    }

    private WalletState state(Map<String, WalletState> states, String employeeId, String name) {
        String key = trim(employeeId);
        if (key == null) {
            key = firstNonBlank(name, "unknown");
        }
        String normalized = key.toLowerCase(Locale.ROOT);
        return states.computeIfAbsent(normalized, ignored -> new WalletState());
    }

    private List<String> parseAttachments(String text) {
        String raw = trim(text);
        if (raw == null) {
            return List.of();
        }
        try {
            JsonNode node = objectMapper.readTree(raw);
            List<String> values = new ArrayList<>();
            if (node.isArray()) {
                node.forEach(item -> addAttachment(values, item.asText(null)));
            } else if (node.isObject()) {
                node.fields().forEachRemaining(entry -> {
                    JsonNode value = entry.getValue();
                    if (value.isArray()) {
                        value.forEach(item -> addAttachment(values, item.asText(null)));
                    } else {
                        addAttachment(values, value.asText(null));
                    }
                });
            } else {
                addAttachment(values, node.asText(null));
            }
            return List.copyOf(values);
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private static void addAttachment(List<String> values, String candidate) {
        String value = trim(candidate);
        if (value != null && (value.startsWith("https://") || value.startsWith("http://"))) {
            values.add(value);
        }
    }

    private Map<String, String> parseCustomFields(String raw) {
        Map<String, String> values = new LinkedHashMap<>();
        if (trim(raw) == null) {
            return values;
        }
        try {
            JsonNode root = objectMapper.readTree(raw);
            root.fields().forEachRemaining(entry -> {
                if (!entry.getValue().isNull()) {
                    values.put(entry.getKey(), trim(entry.getValue().asText()));
                }
            });
        } catch (Exception ignored) {
            // Flat columns remain the fallback for malformed custom fields.
        }
        return values;
    }

    private WalletDataset dataset() {
        WalletDataset current = dataset;
        if (current != null && System.currentTimeMillis() - datasetLoadedAt < DATASET_TTL_MILLIS) {
            return current;
        }
        synchronized (this) {
            current = dataset;
            if (current != null && System.currentTimeMillis() - datasetLoadedAt < DATASET_TTL_MILLIS) {
                return current;
            }
            current = new WalletDataset(
                    repository.findAllWalletTransactions(),
                    repository.findAllWalletFunding(),
                    repository.findAllAdvances(),
                    rolesById(repository.findUserRoles()),
                    Set.copyOf(repository.findMappedWalletTransactions()));
            dataset = current;
            datasetLoadedAt = System.currentTimeMillis();
            return current;
        }
    }

    private static Map<String, String> rolesById(
            List<ExpenseQueryRepository.UserRoleRecord> records) {
        Map<String, String> roles = new java.util.HashMap<>();
        for (ExpenseQueryRepository.UserRoleRecord record : records) {
            String userId = trim(record.userId());
            String role = trim(record.roleName());
            if (userId != null && role != null) {
                roles.put(userId.toLowerCase(java.util.Locale.ROOT), role);
            }
        }
        return Map.copyOf(roles);
    }

    private static boolean hasKnownRole(WalletDataset data, String employeeId) {
        if (employeeId == null || employeeId.isEmpty()) {
            return false;
        }
        if (Character.isWhitespace(employeeId.charAt(0))
                || Character.isWhitespace(employeeId.charAt(employeeId.length() - 1))) {
            return false;
        }
        return data.roles().containsKey(employeeId.toLowerCase(java.util.Locale.ROOT));
    }

    private static boolean isCustomerTransfer(String transactionId) {
        String id = trim(transactionId);
        return id != null && id.toUpperCase(java.util.Locale.ROOT).startsWith("C2B-");
    }

    private static boolean visible(WorkspaceAccess access, String employeeId) {
        return access.allEmployees() || access.canView(employeeId);
    }

    private static LocalDate latestDate(WalletDataset data, WorkspaceAccess access) {
        if (access.allEmployees()) {
            return data.latestDate();
        }
        return java.util.stream.Stream.concat(
                        java.util.stream.Stream.concat(
                                data.transactions().stream()
                                        .filter(row -> visible(access, row.employeeId()))
                                        .map(row -> parseDate(row.timestamp())),
                                data.funding().stream()
                                        .filter(row -> visible(access, row.employeeId()))
                                        .map(row -> parseDate(row.timestamp()))),
                        data.advances().stream()
                                .filter(row -> visible(access, row.employeeId()))
                                .map(row -> parseDate(row.date())))
                .filter(date -> date != null)
                .max(Comparator.naturalOrder())
                .orElse(null);
    }

    private static Range resolveRange(
            LocalDate start, LocalDate end, WalletDataset data, WorkspaceAccess access) {
        if (start == null && end == null) {
            LocalDate latest = latestDate(data, access);
            if (latest == null) {
                LocalDate today = LocalDate.now(DISPLAY_ZONE);
                return new Range(today, today);
            }
            start = LocalDate.of(latest.getYear(), 1, 1);
            end = latest;
        } else if (start == null) {
            start = end;
        } else if (end == null) {
            end = start;
        }
        if (start.isAfter(end)) {
            throw new InvalidFilterException("startDate must be on or before endDate.");
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_RANGE_DAYS) {
            throw new InvalidFilterException("The expense range cannot be longer than 731 days.");
        }
        return new Range(start, end);
    }

    private static LocalDate parseDate(String value) {
        String raw = trim(value);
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
            // Try offset-free timestamps and plain ISO dates.
        }
        try {
            return LocalDateTime.parse(normalized)
                    .atOffset(ZoneOffset.UTC)
                    .atZoneSameInstant(DISPLAY_ZONE)
                    .toLocalDate();
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDate.parse(normalized.substring(0, Math.min(10, normalized.length())));
            } catch (DateTimeParseException ignoredAgain) {
                return null;
            }
        }
    }

    private static double parseAmount(String value) {
        String raw = trim(value);
        if (raw == null) {
            return 0;
        }
        try {
            return Double.parseDouble(raw.replace(",", ""));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            String text = trim(value);
            if (text != null) {
                return text;
            }
        }
        return null;
    }

    private static String trim(String value) {
        if (value == null) {
            return null;
        }
        String result = value.trim();
        return result.isEmpty() ? null : result;
    }

    private static boolean containsAny(String needle, String... values) {
        for (String value : values) {
            if (value != null && value.toLowerCase(Locale.ROOT).contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private record Range(LocalDate start, LocalDate end) {
    }

    private record WalletDataset(
            List<ExpenseQueryRepository.WalletTransactionRecord> transactions,
            List<ExpenseQueryRepository.FundingRecord> funding,
            List<ExpenseQueryRepository.AdvanceRecord> advances,
            Map<String, String> roles,
            Set<String> mappedTransactions) {
        private LocalDate latestDate() {
            return java.util.stream.Stream.concat(
                            java.util.stream.Stream.concat(
                                    transactions.stream().map(row -> parseDate(row.timestamp())),
                                    funding.stream().map(row -> parseDate(row.timestamp()))),
                            advances.stream().map(row -> parseDate(row.date())))
                    .filter(date -> date != null)
                    .max(Comparator.naturalOrder())
                    .orElse(null);
        }
    }

    private static final class WalletState {
        private String employeeId;
        private String name;
        private String phone;
        private String unit;
        private String squad;
        private String territory;
        private double opening;
        private double deposits;
        private double pulledBack;
        private double spent;
        private long spendCount;

        private void updateIdentity(
                String id,
                String candidateName,
                String candidatePhone,
                String candidateUnit,
                String candidateSquad,
                String candidateTerritory) {
            if (trim(employeeId) == null) employeeId = trim(id);
            if (trim(name) == null || "Unknown employee".equalsIgnoreCase(name)) {
                name = firstNonBlank(candidateName, id, "Unknown employee");
            }
            if (trim(phone) == null) phone = trim(candidatePhone);
            if (trim(unit) == null) unit = trim(candidateUnit);
            if (trim(squad) == null) squad = trim(candidateSquad);
            if (trim(territory) == null) territory = trim(candidateTerritory);
        }

        private ExpenseWalletsDto.Wallet toDto() {
            double closing = opening + deposits - pulledBack - spent;
            return new ExpenseWalletsDto.Wallet(
                    employeeId,
                    firstNonBlank(name, employeeId, "Unknown employee"),
                    phone,
                    firstNonBlank(unit, "Unassigned"),
                    firstNonBlank(squad, "Unassigned"),
                    firstNonBlank(territory, "Unassigned"),
                    round(opening),
                    round(deposits),
                    round(pulledBack),
                    round(spent),
                    round(closing),
                    spendCount);
        }
    }
}
