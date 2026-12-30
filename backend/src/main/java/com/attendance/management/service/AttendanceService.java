package com.attendance.management.service;

import com.attendance.management.dto.AttendanceMetaDto;
import com.attendance.management.dto.AttendanceRecordDto;
import com.attendance.management.dto.AttendanceSummaryDto;
import com.attendance.management.dto.HierarchyNodeDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.dto.StatusCountDto;
import com.attendance.management.dto.StatusOptionDto;
import com.attendance.management.entity.AttendanceRecord;
import com.attendance.management.entity.UserDetails;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.AttendanceRepository;
import com.attendance.management.repository.UserDetailsRepository;
import com.attendance.management.repository.projection.HierarchyNameProjection;
import com.attendance.management.repository.projection.HierarchyStatsProjection;
import com.attendance.management.repository.projection.MetaProjection;
import com.attendance.management.repository.projection.StatusCountProjection;
import com.attendance.management.repository.specification.AttendanceSpecifications;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceAccessContext;
import com.attendance.management.security.WorkspaceScopeFilter;
import com.attendance.management.service.AttendanceStatusClassifier.Category;
import com.fasterxml.jackson.databind.JavaType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class AttendanceService {

    private static final Logger log = LoggerFactory.getLogger(AttendanceService.class);
    private static final int MAX_PAGE_SIZE = 200;
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);
    private static final String KEY_SEPARATOR = "\u001f";
    private static final String META_KEY = "attendance-meta";

    private final AttendanceRepository repository;
    private final UserDetailsRepository userDetailsRepository;
    private final AttendanceStatusClassifier classifier;
    private final SnapshotCache snapshotCache;
    private final AttendanceScopeSnapshotStore snapshotStore;
    private final JavaType metaType;
    private final JavaType summaryType;
    private final JavaType hierarchyListType;
    private final JavaType recordsPageType;

    public AttendanceService(AttendanceRepository repository,
                             UserDetailsRepository userDetailsRepository,
                             AttendanceStatusClassifier classifier,
                             SnapshotCache snapshotCache,
                             AttendanceScopeSnapshotStore snapshotStore) {
        this.repository = repository;
        this.userDetailsRepository = userDetailsRepository;
        this.classifier = classifier;
        this.snapshotCache = snapshotCache;
        this.snapshotStore = snapshotStore;
        this.metaType = snapshotCache.type(AttendanceMetaDto.class);
        this.summaryType = snapshotCache.type(AttendanceSummaryDto.class);
        this.hierarchyListType = snapshotCache.type(List.class, HierarchyNodeDto.class);
        this.recordsPageType = snapshotCache.type(PageResponse.class, AttendanceRecordDto.class);
    }

    /**
     * All-time counts come from a scan of the legacy heap. The snapshot cache
     * keeps the result for five minutes, serves the previous value while a
     * background thread refreshes it, and persists it across restarts.
     */
    public AttendanceMetaDto getMeta() {
        WorkspaceScopeFilter.activateAttendanceCurrent();
        WorkspaceAccess access = WorkspaceAccessContext.current();
        if (!access.canViewAllAttendance()) {
            // Scoped workspaces read their small matching slice once into
            // memory instead of rescanning the legacy heap for every request.
            return buildSnapshotMeta(loadScopedSnapshot(access));
        }
        return snapshotCache.get(metaKey(), metaType, this::loadMeta, true);
    }

    private static String metaKey() {
        return META_KEY + KEY_SEPARATOR + scopeKey();
    }

    private AttendanceMetaDto loadMeta() {
        MetaProjection meta = repository.findMeta();
        LocalDate minDate = meta == null ? null : parseDate(meta.getMinDate());
        LocalDate maxDate = meta == null ? null : parseDate(meta.getMaxDate());
        long recordCount = meta == null || meta.getRecordCount() == null ? 0 : meta.getRecordCount();
        long employeeCount = meta == null || meta.getEmployeeCount() == null ? 0 : meta.getEmployeeCount();

        return new AttendanceMetaDto(
                minDate,
                maxDate,
                maxDate,
                recordCount,
                employeeCount,
                buildStatusOptions(repository.countAllStatuses()));
    }

    public List<HierarchyNodeDto> getUnits(LocalDate startDate, LocalDate endDate) {
        WorkspaceScopeFilter.activateAttendanceCurrent();
        DateRange range = resolveRange(startDate, endDate);
        if (range == null) {
            return List.of();
        }
        WorkspaceAccess access = WorkspaceAccessContext.current();
        if (!access.canViewAllAttendance()) {
            return computeSnapshotUnits(loadScopedSnapshot(access), range);
        }
        String key = hierarchyKey("attendance-units", range, null);
        return snapshotCache.get(
                key,
                hierarchyListType,
                () -> computeUnits(range),
                isLatestDay(range));
    }

    private List<HierarchyNodeDto> computeUnits(DateRange range) {
        List<HierarchyNameProjection> names = repository.findUnitNames();
        List<HierarchyStatsProjection> stats = repository.findUnitStats(
                range.start().toString(),
                range.end().toString(),
                classifier.presentStatusesLower(),
                classifier.absentStatusLower());
        return buildNodes(names, stats);
    }

    public List<HierarchyNodeDto> getSquads(String unitId, LocalDate startDate, LocalDate endDate) {
        WorkspaceScopeFilter.activateAttendanceCurrent();
        String normalizedUnitId = requireId(unitId, "unitId");
        DateRange range = resolveRange(startDate, endDate);
        if (range == null) {
            return List.of();
        }
        WorkspaceAccess access = WorkspaceAccessContext.current();
        if (!access.canViewAllAttendance()) {
            return computeSnapshotSquads(loadScopedSnapshot(access), normalizedUnitId, range);
        }
        String key = hierarchyKey("attendance-squads", range, normalizedUnitId);
        return snapshotCache.get(
                key,
                hierarchyListType,
                () -> computeSquads(normalizedUnitId, range),
                false);
    }

    private List<HierarchyNodeDto> computeSquads(String unitId, DateRange range) {
        List<HierarchyNameProjection> names = repository.findSquadNames(unitId);
        List<HierarchyStatsProjection> stats = repository.findSquadStats(
                unitId,
                range.start().toString(),
                range.end().toString(),
                classifier.presentStatusesLower(),
                classifier.absentStatusLower());
        return buildNodes(names, stats);
    }

    public List<HierarchyNodeDto> getTerritories(String squadId, LocalDate startDate, LocalDate endDate) {
        WorkspaceScopeFilter.activateAttendanceCurrent();
        String normalizedSquadId = requireId(squadId, "squadId");
        DateRange range = resolveRange(startDate, endDate);
        if (range == null) {
            return List.of();
        }
        WorkspaceAccess access = WorkspaceAccessContext.current();
        if (!access.canViewAllAttendance()) {
            return computeSnapshotTerritories(loadScopedSnapshot(access), normalizedSquadId, range);
        }
        String key = hierarchyKey("attendance-territories", range, normalizedSquadId);
        return snapshotCache.get(
                key,
                hierarchyListType,
                () -> computeTerritories(normalizedSquadId, range),
                false);
    }

    private List<HierarchyNodeDto> computeTerritories(String squadId, DateRange range) {
        List<HierarchyNameProjection> names = repository.findTerritoryNames(squadId);
        List<HierarchyStatsProjection> stats = repository.findTerritoryStats(
                squadId,
                range.start().toString(),
                range.end().toString(),
                classifier.presentStatusesLower(),
                classifier.absentStatusLower());
        return buildNodes(names, stats);
    }

    public PageResponse<AttendanceRecordDto> getRecords(
            String unitId,
            String squadId,
            String territoryId,
            boolean blankHierarchy,
            String search,
            String status,
            LocalDate startDate,
            LocalDate endDate,
            int page,
            int size) {

        WorkspaceScopeFilter.activateAttendanceCurrent();
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        DateRange range = resolveRange(startDate, endDate);
        if (range == null) {
            return new PageResponse<>(List.of(), safePage, safeSize, 0, 0, true, true);
        }

        String normalizedUnitId = blankToNull(unitId);
        String normalizedSquadId = blankToNull(squadId);
        String normalizedTerritoryId = blankToNull(territoryId);
        String statusValue = normalizeRecordStatus(status);
        String searchTerm = blankToNull(search);

        WorkspaceAccess access = WorkspaceAccessContext.current();
        if (!access.canViewAllAttendance()) {
            return computeSnapshotRecords(
                    loadScopedSnapshot(access), range,
                    normalizedUnitId, normalizedSquadId, normalizedTerritoryId,
                    blankHierarchy, statusValue, searchTerm, safePage, safeSize);
        }

        String key = recordsKey(
                range, normalizedUnitId, normalizedSquadId, normalizedTerritoryId,
                blankHierarchy, statusValue, searchTerm, safePage, safeSize);
        boolean persistent = safePage == 0
                && isLatestDay(range)
                && normalizedUnitId == null
                && normalizedSquadId == null
                && normalizedTerritoryId == null
                && !blankHierarchy
                && statusValue == null
                && searchTerm == null;

        return snapshotCache.get(
                key,
                recordsPageType,
                () -> computeRecords(
                        range, normalizedUnitId, normalizedSquadId, normalizedTerritoryId,
                        blankHierarchy, statusValue, searchTerm, safePage, safeSize),
                persistent);
    }

    private PageResponse<AttendanceRecordDto> computeRecords(
            DateRange range,
            String unitId,
            String squadId,
            String territoryId,
            boolean blankHierarchy,
            String statusValue,
            String searchTerm,
            int page,
            int size) {

        Specification<AttendanceRecord> specification = AttendanceSpecifications.filtered(
                range.start(),
                range.end(),
                unitId,
                squadId,
                territoryId,
                blankHierarchy,
                statusValue,
                searchTerm);

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("attendanceDate"),
                        Sort.Order.asc("userName"),
                        Sort.Order.asc("id")));

        Page<AttendanceRecord> records = repository.findAll(specification, pageable);
        Map<String, String> directoryNames = loadDirectoryNames(records.getContent());
        Page<AttendanceRecordDto> result = records
                .map(record -> toRecordDto(record, directoryNames));
        return PageResponse.from(result);
    }

    public AttendanceSummaryDto getSummary(
            String unitId,
            String squadId,
            String territoryId,
            String search,
            String status,
            LocalDate startDate,
            LocalDate endDate) {

        WorkspaceScopeFilter.activateAttendanceCurrent();
        DateRange range = resolveRange(startDate, endDate);
        if (range == null) {
            return emptySummary(null, null);
        }

        String normalizedUnitId = blankToNull(unitId);
        String normalizedSquadId = blankToNull(squadId);
        String normalizedTerritoryId = blankToNull(territoryId);
        String searchTerm = normalizeSearch(search);
        StatusFilter statusFilter = normalizeStatusFilter(status);

        WorkspaceAccess access = WorkspaceAccessContext.current();
        if (!access.canViewAllAttendance()) {
            return computeSnapshotSummary(
                    loadScopedSnapshot(access), range,
                    normalizedUnitId, normalizedSquadId, normalizedTerritoryId,
                    statusFilter, searchTerm);
        }

        String key = summaryKey(
                range, normalizedUnitId, normalizedSquadId, normalizedTerritoryId,
                statusFilter, searchTerm);
        boolean persistent = isLatestDay(range)
                && normalizedUnitId == null
                && normalizedSquadId == null
                && normalizedTerritoryId == null
                && statusFilter.mode() == 0
                && searchTerm == null;

        return snapshotCache.get(
                key,
                summaryType,
                () -> computeSummary(
                        range, normalizedUnitId, normalizedSquadId, normalizedTerritoryId,
                        statusFilter, searchTerm),
                persistent);
    }

    /**
     * Computes a summary from the legacy heap. Callers should go through
     * {@link #getSummary} so the result is cached; this method is also used by
     * the latest-day refresh.
     */
    private AttendanceSummaryDto computeSummary(
            DateRange range,
            String unitId,
            String squadId,
            String territoryId,
            StatusFilter statusFilter,
            String searchTerm) {

        List<StatusCountProjection> counts = repository.summarise(
                range.start().toString(),
                range.end().toString(),
                unitId,
                squadId,
                territoryId,
                statusFilter.mode(),
                statusFilter.value(),
                searchTerm);

        long employeeCount = repository.countDistinctEmployees(
                range.start().toString(),
                range.end().toString(),
                blankToNull(unitId),
                blankToNull(squadId),
                blankToNull(territoryId),
                statusFilter.mode(),
                statusFilter.value(),
                searchTerm);

        long recordCount = 0;
        long presentCount = 0;
        long absentCount = 0;
        long halfDayCount = 0;
        long inProgressCount = 0;
        long notMarkedCount = 0;
        long unknownCount = 0;

        Map<String, StatusAccumulator> breakdownMap = new LinkedHashMap<>();

        for (StatusCountProjection countProjection : counts) {
            long count = countProjection.getRecordCount() == null ? 0 : countProjection.getRecordCount();
            Category category = classifier.categorize(countProjection.getStatus());
            recordCount += count;

            if (category.countsAsPresent()) {
                presentCount += count;
            }
            switch (category) {
                case ABSENT -> absentCount += count;
                case HALF_DAY -> halfDayCount += count;
                case IN_PROGRESS -> inProgressCount += count;
                case NOT_MARKED -> notMarkedCount += count;
                case UNKNOWN -> unknownCount += count;
                case PRESENT -> {
                    // Already included in presentCount.
                }
            }

            StatusAccumulator accumulator = accumulatorFor(countProjection.getStatus(), count);
            breakdownMap.merge(accumulator.key(), accumulator, StatusAccumulator::merge);
        }

        List<StatusCountDto> breakdown = breakdownMap.values().stream()
                .sorted(statusAccumulatorComparator())
                .map(a -> new StatusCountDto(a.value(), a.label(), a.category().code(), a.count()))
                .toList();

        int presentPercent = recordCount == 0
                ? 0
                : (int) Math.round(presentCount * 100.0 / recordCount);

        return new AttendanceSummaryDto(
                range.start(),
                range.end(),
                employeeCount,
                recordCount,
                presentCount,
                absentCount,
                halfDayCount,
                inProgressCount,
                notMarkedCount,
                unknownCount,
                presentPercent,
                breakdown);
    }

    /**
     * Recomputes and stores the unfiltered latest-day summary and unit list.
     * Called at startup and by the scheduled refresh. It goes through the
     * same per-key lock as a live request, so a page load during warm-up
     * waits for the scan instead of starting a second one.
     */
    public void refreshDefaultSnapshot() {
        WorkspaceScopeFilter.activateAttendanceCurrent();
        LocalDate latest = parseDate(repository.findLatestDate());
        if (latest == null) {
            return;
        }

        DateRange range = new DateRange(latest, latest);
        StatusFilter noStatus = new StatusFilter(0, null);

        long startedAt = System.nanoTime();
        snapshotCache.get(
                summaryKey(range, null, null, null, noStatus, null),
                summaryType,
                () -> computeSummary(range, null, null, null, noStatus, null),
                true);
        snapshotCache.get(
                hierarchyKey("attendance-units", range, null),
                hierarchyListType,
                () -> computeUnits(range),
                true);
        snapshotCache.get(
                recordsKey(range, null, null, null, false, null, null, 0, 20),
                recordsPageType,
                () -> computeRecords(range, null, null, null, false, null, null, 0, 20),
                true);

        log.info("Attendance latest-day snapshot ready in {} ms",
                (System.nanoTime() - startedAt) / 1_000_000);
    }

    private String summaryKey(DateRange range,
                              String unitId,
                              String squadId,
                              String territoryId,
                              StatusFilter statusFilter,
                              String searchTerm) {
        return String.join(KEY_SEPARATOR,
                "attendance-summary",
                scopeKey(),
                range.start().toString(),
                range.end().toString(),
                keyValue(unitId),
                keyValue(squadId),
                keyValue(territoryId),
                Integer.toString(statusFilter.mode()),
                keyValue(statusFilter.value()),
                keyValue(searchTerm));
    }

    private static String hierarchyKey(String kind, DateRange range, String parentId) {
        return String.join(KEY_SEPARATOR,
                kind,
                scopeKey(),
                range.start().toString(),
                range.end().toString(),
                keyValue(parentId));
    }

    private static String recordsKey(
            DateRange range,
            String unitId,
            String squadId,
            String territoryId,
            boolean blankHierarchy,
            String statusValue,
            String searchTerm,
            int page,
            int size) {
        return String.join(KEY_SEPARATOR,
                "attendance-records-v3",
                scopeKey(),
                range.start().toString(),
                range.end().toString(),
                keyValue(unitId),
                keyValue(squadId),
                keyValue(territoryId),
                blankHierarchy ? "1" : "0",
                keyValue(statusValue),
                keyValue(searchTerm),
                Integer.toString(page),
                Integer.toString(size));
    }

    private static String scopeKey() {
        return WorkspaceAccessContext.current().cacheKey();
    }

    private static String keyValue(String value) {
        return value == null ? "" : value;
    }

    private boolean isLatestDay(DateRange range) {
        LocalDate latest = getMeta().latestDate();
        return latest != null
                && latest.equals(range.start())
                && latest.equals(range.end());
    }

    private AttendanceScopeSnapshotStore.Snapshot loadScopedSnapshot(WorkspaceAccess access) {
        return snapshotStore.get(access.visibleUserNames());
    }

    private AttendanceMetaDto buildSnapshotMeta(AttendanceScopeSnapshotStore.Snapshot snapshot) {
        List<AttendanceScopeSnapshotStore.Row> rows = snapshot.rows();
        long datedCount = 0;
        String minRaw = null;
        String maxRaw = null;
        Set<String> employees = new LinkedHashSet<>();
        for (AttendanceScopeSnapshotStore.Row row : rows) {
            String date = blankToNull(row.attendanceDate());
            if (date == null) {
                continue;
            }
            datedCount++;
            if (minRaw == null || date.compareTo(minRaw) < 0) {
                minRaw = date;
            }
            if (maxRaw == null || date.compareTo(maxRaw) > 0) {
                maxRaw = date;
            }
            String employee = normalizeUserKey(row.userName());
            if (employee != null) {
                employees.add(employee);
            }
        }
        Map<String, Long> statusCounts = new LinkedHashMap<>();
        for (AttendanceScopeSnapshotStore.Row row : rows) {
            statusCounts.merge(row.attendanceStatus(), 1L, Long::sum);
        }
        LocalDate minDate = parseDate(minRaw);
        LocalDate maxDate = parseDate(maxRaw);
        return new AttendanceMetaDto(
                minDate,
                maxDate,
                maxDate,
                datedCount,
                employees.size(),
                buildStatusOptions(snapshotStatusProjections(statusCounts)));
    }

    private List<HierarchyNodeDto> computeSnapshotUnits(
            AttendanceScopeSnapshotStore.Snapshot snapshot, DateRange range) {
        List<AttendanceScopeSnapshotStore.Row> rows = snapshot.rows();
        List<HierarchyNameProjection> names = snapshotNames(
                rows, row -> true,
                AttendanceScopeSnapshotStore.Row::l2Id,
                AttendanceScopeSnapshotStore.Row::l2Name);
        List<HierarchyStatsProjection> stats = snapshotStats(
                rows, range,
                row -> true,
                AttendanceScopeSnapshotStore.Row::l2Id,
                AttendanceScopeSnapshotStore.Row::l4Id);
        return buildNodes(names, stats);
    }

    private List<HierarchyNodeDto> computeSnapshotSquads(
            AttendanceScopeSnapshotStore.Snapshot snapshot, String unitId, DateRange range) {
        List<AttendanceScopeSnapshotStore.Row> rows = snapshot.rows();
        List<HierarchyNameProjection> names = snapshotNames(
                rows, row -> matchesId(row.l2Id(), unitId),
                AttendanceScopeSnapshotStore.Row::l3Id,
                AttendanceScopeSnapshotStore.Row::l3Name);
        List<HierarchyStatsProjection> stats = snapshotStats(
                rows, range,
                row -> matchesId(row.l2Id(), unitId),
                AttendanceScopeSnapshotStore.Row::l3Id,
                AttendanceScopeSnapshotStore.Row::l4Id);
        return buildNodes(names, stats);
    }

    private List<HierarchyNodeDto> computeSnapshotTerritories(
            AttendanceScopeSnapshotStore.Snapshot snapshot, String squadId, DateRange range) {
        List<AttendanceScopeSnapshotStore.Row> rows = snapshot.rows();
        List<HierarchyNameProjection> names = snapshotNames(
                rows, row -> matchesId(row.l3Id(), squadId),
                AttendanceScopeSnapshotStore.Row::l4Id,
                AttendanceScopeSnapshotStore.Row::l4Name);
        List<HierarchyStatsProjection> stats = snapshotStats(
                rows, range,
                row -> matchesId(row.l3Id(), squadId),
                AttendanceScopeSnapshotStore.Row::l4Id,
                AttendanceScopeSnapshotStore.Row::l5Id);
        return buildNodes(names, stats);
    }

    private List<HierarchyNameProjection> snapshotNames(
            List<AttendanceScopeSnapshotStore.Row> rows,
            java.util.function.Predicate<AttendanceScopeSnapshotStore.Row> filter,
            java.util.function.Function<AttendanceScopeSnapshotStore.Row, String> idFn,
            java.util.function.Function<AttendanceScopeSnapshotStore.Row, String> nameFn) {
        Map<String, Map<String, Long>> grouped = new LinkedHashMap<>();
        for (AttendanceScopeSnapshotStore.Row row : rows) {
            if (!filter.test(row)) {
                continue;
            }
            String id = blankToNull(idFn.apply(row));
            String name = blankToNull(nameFn.apply(row));
            if (id == null || name == null) {
                continue;
            }
            grouped.computeIfAbsent(id, ignored -> new LinkedHashMap<>())
                    .merge(name, 1L, Long::sum);
        }
        List<HierarchyNameProjection> result = new ArrayList<>();
        for (Map.Entry<String, Map<String, Long>> idEntry : grouped.entrySet()) {
            for (Map.Entry<String, Long> nameEntry : idEntry.getValue().entrySet()) {
                result.add(new SnapshotHierarchyName(
                        idEntry.getKey(), nameEntry.getKey(), nameEntry.getValue()));
            }
        }
        return result;
    }

    private List<HierarchyStatsProjection> snapshotStats(
            List<AttendanceScopeSnapshotStore.Row> rows,
            DateRange range,
            java.util.function.Predicate<AttendanceScopeSnapshotStore.Row> filter,
            java.util.function.Function<AttendanceScopeSnapshotStore.Row, String> idFn,
            java.util.function.Function<AttendanceScopeSnapshotStore.Row, String> locationFn) {
        Map<String, SnapshotStatsAccumulator> grouped = new LinkedHashMap<>();
        for (AttendanceScopeSnapshotStore.Row row : rows) {
            if (!inSnapshotDateRange(row, range) || !filter.test(row)) {
                continue;
            }
            String id = blankToNull(idFn.apply(row));
            if (id == null) {
                continue;
            }
            SnapshotStatsAccumulator accumulator = grouped.computeIfAbsent(
                    id, ignored -> new SnapshotStatsAccumulator());
            accumulator.add(
                    normalizeUserKey(row.userName()),
                    classifier.categorize(row.attendanceStatus()),
                    blankToNull(locationFn.apply(row)));
        }
        List<HierarchyStatsProjection> result = new ArrayList<>();
        for (Map.Entry<String, SnapshotStatsAccumulator> entry : grouped.entrySet()) {
            result.add(entry.getValue().toProjection(entry.getKey()));
        }
        return result;
    }

    private AttendanceSummaryDto computeSnapshotSummary(
            AttendanceScopeSnapshotStore.Snapshot snapshot,
            DateRange range,
            String unitId,
            String squadId,
            String territoryId,
            StatusFilter statusFilter,
            String searchTerm) {
        List<AttendanceScopeSnapshotStore.Row> rows = new ArrayList<>();
        for (AttendanceScopeSnapshotStore.Row row : snapshot.rows()) {
            if (!inSnapshotDateRange(row, range)
                    || !matchesId(row.l2Id(), unitId)
                    || !matchesId(row.l3Id(), squadId)
                    || !matchesId(row.l4Id(), territoryId)
                    || !matchesStatusFilterRow(row.attendanceStatus(), statusFilter)
                    || !matchesSnapshotSearch(row, searchTerm)) {
                continue;
            }
            rows.add(row);
        }
        Set<String> employees = new LinkedHashSet<>();
        Map<String, Long> statusCounts = new LinkedHashMap<>();
        for (AttendanceScopeSnapshotStore.Row row : rows) {
            String employee = normalizeUserKey(row.userName());
            if (employee != null) {
                employees.add(employee);
            }
            statusCounts.merge(row.attendanceStatus(), 1L, Long::sum);
        }

        long recordCount = 0;
        long presentCount = 0;
        long absentCount = 0;
        long halfDayCount = 0;
        long inProgressCount = 0;
        long notMarkedCount = 0;
        long unknownCount = 0;
        Map<String, StatusAccumulator> breakdownMap = new LinkedHashMap<>();
        for (Map.Entry<String, Long> entry : statusCounts.entrySet()) {
            long count = entry.getValue();
            Category category = classifier.categorize(entry.getKey());
            recordCount += count;
            if (category.countsAsPresent()) {
                presentCount += count;
            }
            switch (category) {
                case ABSENT -> absentCount += count;
                case HALF_DAY -> halfDayCount += count;
                case IN_PROGRESS -> inProgressCount += count;
                case NOT_MARKED -> notMarkedCount += count;
                case UNKNOWN -> unknownCount += count;
                case PRESENT -> {
                    // Already included in presentCount.
                }
            }
            StatusAccumulator accumulator = accumulatorFor(entry.getKey(), count);
            breakdownMap.merge(accumulator.key(), accumulator, StatusAccumulator::merge);
        }
        List<StatusCountDto> breakdown = breakdownMap.values().stream()
                .sorted(statusAccumulatorComparator())
                .map(a -> new StatusCountDto(a.value(), a.label(), a.category().code(), a.count()))
                .toList();
        int presentPercent = recordCount == 0
                ? 0
                : (int) Math.round(presentCount * 100.0 / recordCount);
        return new AttendanceSummaryDto(
                range.start(),
                range.end(),
                employees.size(),
                recordCount,
                presentCount,
                absentCount,
                halfDayCount,
                inProgressCount,
                notMarkedCount,
                unknownCount,
                presentPercent,
                breakdown);
    }

    private PageResponse<AttendanceRecordDto> computeSnapshotRecords(
            AttendanceScopeSnapshotStore.Snapshot snapshot,
            DateRange range,
            String unitId,
            String squadId,
            String territoryId,
            boolean blankHierarchy,
            String statusValue,
            String searchTerm,
            int safePage,
            int safeSize) {
        List<AttendanceScopeSnapshotStore.Row> filtered = new ArrayList<>();
        for (AttendanceScopeSnapshotStore.Row row : snapshot.rows()) {
            if (!inSnapshotDateRange(row, range)
                    || !matchesId(row.l2Id(), unitId)
                    || !matchesId(row.l3Id(), squadId)
                    || !matchesId(row.l4Id(), territoryId)) {
                continue;
            }
            if (blankHierarchy && !isBlankHierarchy(row)) {
                continue;
            }
            if (!matchesRecordStatus(row.attendanceStatus(), statusValue)
                    || !matchesSnapshotSearch(row, searchTerm)) {
                continue;
            }
            filtered.add(row);
        }
        filtered.sort(snapshotRecordComparator());
        int total = filtered.size();
        int totalPages = total == 0 ? 0 : (total + safeSize - 1) / safeSize;
        int from = Math.min(total, safePage * safeSize);
        int to = Math.min(total, from + safeSize);
        List<AttendanceScopeSnapshotStore.Row> pageRows = filtered.subList(from, to);
        Map<String, String> directoryNames = snapshotDirectoryNames(pageRows);
        List<AttendanceRecordDto> content = pageRows.stream()
                .map(row -> toRecordDto(row, directoryNames))
                .toList();
        return new PageResponse<>(
                content,
                safePage,
                safeSize,
                total,
                totalPages,
                safePage == 0,
                safePage >= Math.max(totalPages - 1, 0));
    }

    private static boolean inSnapshotDateRange(
            AttendanceScopeSnapshotStore.Row row, DateRange range) {
        if (row.attendanceDate() == null) {
            return false;
        }
        String date = row.attendanceDate().trim();
        if (date.isEmpty()) {
            return false;
        }
        return date.compareTo(range.start().toString()) >= 0
                && date.compareTo(range.end().toString()) <= 0;
    }

    private static boolean isBlankHierarchy(AttendanceScopeSnapshotStore.Row row) {
        return row.l2Id() == null || row.l2Id().trim().isEmpty()
                || row.l3Id() == null || row.l3Id().trim().isEmpty();
    }

    private static boolean matchesId(String actual, String expected) {
        if (expected == null) {
            return true;
        }
        return actual != null && actual.trim().equalsIgnoreCase(expected.trim());
    }

    private static boolean matchesStatusFilterRow(String rawStatus, StatusFilter filter) {
        if (filter.mode() == 0) {
            return true;
        }
        if (filter.mode() == 2) {
            return rawStatus == null || rawStatus.trim().isEmpty();
        }
        return rawStatus != null
                && rawStatus.trim().toLowerCase(Locale.ROOT).equals(filter.value());
    }

    private static boolean matchesRecordStatus(String rawStatus, String statusValue) {
        if (statusValue == null) {
            return true;
        }
        if (AttendanceStatusClassifier.BLANK_STATUS_FILTER.equalsIgnoreCase(statusValue)) {
            return rawStatus == null || rawStatus.trim().isEmpty();
        }
        return rawStatus != null
                && rawStatus.trim().toLowerCase(Locale.ROOT)
                        .equals(statusValue.trim().toLowerCase(Locale.ROOT));
    }

    private static boolean matchesSnapshotSearch(
            AttendanceScopeSnapshotStore.Row row, String searchTerm) {
        if (searchTerm == null || searchTerm.isBlank()) {
            return true;
        }
        String needle = searchTerm.trim().toLowerCase(Locale.ROOT);
        return containsLower(row.userName(), needle)
                || containsLower(row.userFirstName(), needle)
                || containsLower(row.attendanceLocalId(), needle);
    }

    private static boolean containsLower(String value, String needleLower) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needleLower);
    }

    private static Comparator<AttendanceScopeSnapshotStore.Row> snapshotRecordComparator() {
        return Comparator
                .comparing(
                        (AttendanceScopeSnapshotStore.Row row) ->
                                row.attendanceDate() == null ? null : row.attendanceDate().trim(),
                        Comparator.nullsLast(Comparator.<String>reverseOrder()))
                .thenComparing(
                        row -> row.userName() == null ? null : row.userName().trim(),
                        Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(
                        row -> row.id() == null ? null : row.id().trim(),
                        Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER));
    }

    private List<StatusCountProjection> snapshotStatusProjections(Map<String, Long> counts) {
        List<StatusCountProjection> projections = new ArrayList<>();
        for (Map.Entry<String, Long> entry : counts.entrySet()) {
            projections.add(new SnapshotStatusCount(entry.getKey(), entry.getValue()));
        }
        return projections;
    }

    private static String normalizeUserKey(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed.toLowerCase(Locale.ROOT);
    }

    private Map<String, String> snapshotDirectoryNames(
            List<AttendanceScopeSnapshotStore.Row> rows) {
        Set<String> missingNames = new LinkedHashSet<>();
        for (AttendanceScopeSnapshotStore.Row row : rows) {
            if (blankToNull(row.userFirstName()) == null) {
                String username = blankToNull(row.userName());
                if (username != null) {
                    missingNames.add(username);
                }
            }
        }
        if (missingNames.isEmpty()) {
            return Map.of();
        }
        Map<String, String> names = new LinkedHashMap<>();
        for (UserDetails user : userDetailsRepository.findByUserNameIn(missingNames)) {
            String username = blankToNull(user.getUserName());
            String fullName = fullName(user.getFirstName(), user.getLastName());
            if (username != null && fullName != null) {
                names.put(username.toLowerCase(Locale.ROOT), fullName);
            }
        }
        return names;
    }

    private AttendanceRecordDto toRecordDto(
            AttendanceScopeSnapshotStore.Row row, Map<String, String> directoryNames) {
        Category category = classifier.categorize(row.attendanceStatus());
        String username = blankToNull(row.userName());
        String employeeName = blankToNull(row.userFirstName());
        if (employeeName == null && username != null) {
            employeeName = directoryNames.get(username.toLowerCase(Locale.ROOT));
        }
        if (employeeName == null) {
            employeeName = username;
        }
        return new AttendanceRecordDto(
                row.id(),
                username,
                employeeName,
                parseDate(row.attendanceDate()),
                blankToNull(row.attendanceStatus()),
                classifier.label(row.attendanceStatus()),
                category.code(),
                formatPunchTime(row.punchInTime()),
                formatPunchTime(row.punchOutTime()),
                blankToNull(row.duration()),
                blankToNull(row.l2Id()),
                blankToNull(row.l2Name()),
                blankToNull(row.l3Id()),
                blankToNull(row.l3Name()),
                blankToNull(row.l4Id()),
                blankToNull(row.l4Name()),
                blankToNull(row.l1Id()),
                blankToNull(row.l1Name()),
                blankToNull(row.l5Id()),
                blankToNull(row.l5Name()),
                blankToNull(row.punchInLatitude()),
                blankToNull(row.punchInLongitude()),
                blankToNull(row.punchOutLatitude()),
                blankToNull(row.punchOutLongitude()));
    }

    private static final class SnapshotStatsAccumulator {
        private long recordCount;
        private long presentCount;
        private long absentCount;
        private final Set<String> employees = new LinkedHashSet<>();
        private final Set<String> locations = new LinkedHashSet<>();

        private void add(String employeeKey, Category category, String location) {
            recordCount++;
            if (employeeKey != null) {
                employees.add(employeeKey);
            }
            if (category.countsAsPresent()) {
                presentCount++;
            }
            if (category == Category.ABSENT) {
                absentCount++;
            }
            if (location != null) {
                locations.add(location);
            }
        }

        private HierarchyStatsProjection toProjection(String id) {
            return new SnapshotHierarchyStats(
                    id, (long) employees.size(), presentCount, absentCount,
                    recordCount, (long) locations.size());
        }
    }

    private record SnapshotHierarchyName(String id, String name, Long useCount)
            implements HierarchyNameProjection {
        @Override
        public String getId() {
            return id;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public Long getUseCount() {
            return useCount;
        }
    }

    private record SnapshotHierarchyStats(
            String id,
            Long employeeCount,
            Long presentCount,
            Long absentCount,
            Long recordCount,
            Long locationCount) implements HierarchyStatsProjection {
        @Override
        public String getId() {
            return id;
        }

        @Override
        public Long getEmployeeCount() {
            return employeeCount;
        }

        @Override
        public Long getPresentCount() {
            return presentCount;
        }

        @Override
        public Long getAbsentCount() {
            return absentCount;
        }

        @Override
        public Long getRecordCount() {
            return recordCount;
        }

        @Override
        public Long getLocationCount() {
            return locationCount;
        }
    }

    private record SnapshotStatusCount(String status, Long recordCount)
            implements StatusCountProjection {
        @Override
        public String getStatus() {
            return status;
        }

        @Override
        public Long getRecordCount() {
            return recordCount;
        }
    }

    private List<HierarchyNodeDto> buildNodes(List<HierarchyNameProjection> names,
                                              List<HierarchyStatsProjection> stats) {
        Map<String, CanonicalName> canonicalNames = new LinkedHashMap<>();
        for (HierarchyNameProjection name : names) {
            String id = name.getId();
            if (id == null || id.isBlank()) {
                continue;
            }
            long useCount = name.getUseCount() == null ? 0 : name.getUseCount();
            String value = name.getName() == null ? "" : name.getName().trim();
            CanonicalName candidate = new CanonicalName(id, value, useCount);
            canonicalNames.merge(id, candidate, CanonicalName::moreCommon);
        }

        Map<String, HierarchyStatsProjection> statsById = new LinkedHashMap<>();
        for (HierarchyStatsProjection stat : stats) {
            if (stat.getId() != null) {
                statsById.put(stat.getId(), stat);
            }
        }

        // Only return nodes that have records in the selected date range. The
        // all-time name query is used for canonical spelling, but historical
        // squads/territories with no rows on the chosen date must not appear
        // as empty tiles.
        List<HierarchyNodeDto> nodes = new ArrayList<>();
        for (HierarchyStatsProjection stat : statsById.values()) {
            String id = stat.getId();
            CanonicalName canonical = canonicalNames.get(id);
            String name = canonical == null || canonical.name().isBlank() ? id : canonical.name();
            long employeeCount = stat.getEmployeeCount() == null ? 0 : stat.getEmployeeCount();
            long presentCount = stat.getPresentCount() == null ? 0 : stat.getPresentCount();
            long absentCount = stat.getAbsentCount() == null ? 0 : stat.getAbsentCount();
            long recordCount = stat.getRecordCount() == null ? 0 : stat.getRecordCount();
            long locationCount = stat.getLocationCount() == null ? 0 : stat.getLocationCount();
            int presentPercent = recordCount == 0
                    ? 0
                    : (int) Math.round(presentCount * 100.0 / recordCount);

            nodes.add(new HierarchyNodeDto(
                    id,
                    name,
                    employeeCount,
                    presentCount,
                    absentCount,
                    recordCount,
                    presentPercent,
                    locationCount));
        }

        nodes.sort(Comparator
                .comparingLong(HierarchyNodeDto::employeeCount)
                .reversed()
                .thenComparing(HierarchyNodeDto::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(HierarchyNodeDto::id));
        return nodes;
    }

    private List<StatusOptionDto> buildStatusOptions(List<StatusCountProjection> counts) {
        Map<String, StatusAccumulator> map = new LinkedHashMap<>();
        for (StatusCountProjection count : counts) {
            long value = count.getRecordCount() == null ? 0 : count.getRecordCount();
            StatusAccumulator accumulator = accumulatorFor(count.getStatus(), value);
            map.merge(accumulator.key(), accumulator, StatusAccumulator::merge);
        }
        return map.values().stream()
                .sorted(statusAccumulatorComparator())
                .map(a -> new StatusOptionDto(a.value(), a.label(), a.count()))
                .toList();
    }

    private StatusAccumulator accumulatorFor(String rawStatus, long count) {
        Category category = classifier.categorize(rawStatus);
        if (category == Category.NOT_MARKED) {
            return new StatusAccumulator(
                    "__blank__",
                    AttendanceStatusClassifier.BLANK_STATUS_FILTER,
                    "Not marked",
                    category,
                    count);
        }
        String label = classifier.label(rawStatus);
        return new StatusAccumulator(
                label.toLowerCase(Locale.ROOT),
                label,
                label,
                category,
                count);
    }

    private Comparator<StatusAccumulator> statusAccumulatorComparator() {
        return Comparator
                .comparingInt((StatusAccumulator a) -> a.category().ordinal())
                .thenComparing(Comparator.comparingLong(StatusAccumulator::count).reversed())
                .thenComparing(StatusAccumulator::label, String.CASE_INSENSITIVE_ORDER);
    }

    private Map<String, String> loadDirectoryNames(List<AttendanceRecord> records) {
        Set<String> missingNames = new LinkedHashSet<>();
        for (AttendanceRecord record : records) {
            if (blankToNull(record.getUserFirstName()) == null) {
                String username = blankToNull(record.getUserName());
                if (username != null) {
                    missingNames.add(username);
                }
            }
        }
        if (missingNames.isEmpty()) {
            return Map.of();
        }

        Map<String, String> names = new LinkedHashMap<>();
        for (UserDetails user : userDetailsRepository.findByUserNameIn(missingNames)) {
            String username = blankToNull(user.getUserName());
            String fullName = fullName(user.getFirstName(), user.getLastName());
            if (username != null && fullName != null) {
                names.put(username.toLowerCase(Locale.ROOT), fullName);
            }
        }
        return names;
    }

    private String fullName(String firstName, String lastName) {
        String first = blankToNull(firstName);
        String last = blankToNull(lastName);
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

    private AttendanceRecordDto toRecordDto(AttendanceRecord record,
                                            Map<String, String> directoryNames) {
        Category category = classifier.categorize(record.getAttendanceStatus());
        String username = blankToNull(record.getUserName());
        String employeeName = blankToNull(record.getUserFirstName());
        if (employeeName == null && username != null) {
            employeeName = directoryNames.get(username.toLowerCase(Locale.ROOT));
        }
        if (employeeName == null) {
            employeeName = username;
        }

        return new AttendanceRecordDto(
                record.getId(),
                username,
                employeeName,
                parseDate(record.getAttendanceDate()),
                blankToNull(record.getAttendanceStatus()),
                classifier.label(record.getAttendanceStatus()),
                category.code(),
                formatPunchTime(record.getPunchInTime()),
                formatPunchTime(record.getPunchOutTime()),
                blankToNull(record.getDuration()),
                blankToNull(record.getL2Id()),
                blankToNull(record.getL2Name()),
                blankToNull(record.getL3Id()),
                blankToNull(record.getL3Name()),
                blankToNull(record.getL4Id()),
                blankToNull(record.getL4Name()),
                blankToNull(record.getL1Id()),
                blankToNull(record.getL1Name()),
                blankToNull(record.getL5Id()),
                blankToNull(record.getL5Name()),
                blankToNull(record.getPunchInLatitude()),
                blankToNull(record.getPunchInLongitude()),
                blankToNull(record.getPunchOutLatitude()),
                blankToNull(record.getPunchOutLongitude()));
    }

    private DateRange resolveRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null && endDate == null) {
            LocalDate latest = getMeta().latestDate();
            return latest == null ? null : new DateRange(latest, latest);
        }
        LocalDate start = startDate != null ? startDate : endDate;
        LocalDate end = endDate != null ? endDate : startDate;
        if (start.isAfter(end)) {
            throw new InvalidFilterException("startDate must be on or before endDate.");
        }
        return new DateRange(start, end);
    }

    private String requireId(String value, String parameterName) {
        if (value == null || value.isBlank()) {
            throw new InvalidFilterException(parameterName + " is required.");
        }
        return value.trim();
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String normalizeSearch(String search) {
        String value = blankToNull(search);
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }

    /** Returns the exact value for the Specification, including the blank sentinel. */
    private String normalizeRecordStatus(String status) {
        StatusFilter filter = normalizeStatusFilter(status);
        if (filter.mode() == 0) {
            return null;
        }
        if (filter.mode() == 2) {
            return AttendanceStatusClassifier.BLANK_STATUS_FILTER;
        }
        return filter.value();
    }

    private StatusFilter normalizeStatusFilter(String status) {
        String value = blankToNull(status);
        if (value == null) {
            return new StatusFilter(0, null);
        }
        if (AttendanceStatusClassifier.BLANK_STATUS_FILTER.equalsIgnoreCase(value)) {
            return new StatusFilter(2, null);
        }
        return new StatusFilter(1, value.toLowerCase(Locale.ROOT));
    }

    private AttendanceSummaryDto emptySummary(LocalDate startDate, LocalDate endDate) {
        return new AttendanceSummaryDto(
                startDate, endDate, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of());
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    /**
     * The legacy attendance export stores punch values as local wall-clock
     * timestamps without an offset. Preserve the stored clock value and format
     * it as 12-hour IST-style time; do not apply a second timezone shift.
     */
    private String formatPunchTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String raw = value.trim();
        String normalized = raw.replace(' ', 'T')
                .replaceFirst("([+-]\\d{2})(\\d{2})$", "$1:$2");
        try {
            return LocalDateTime.parse(normalized).format(TIME_FORMAT);
        } catch (DateTimeParseException ignored) {
            // Try timestamps that explicitly carry an offset.
        }
        try {
            return OffsetDateTime.parse(normalized).toLocalTime().format(TIME_FORMAT);
        } catch (DateTimeParseException ignored) {
            // Try a legacy time-only value below.
        }
        try {
            return LocalTime.parse(raw).format(TIME_FORMAT);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(normalized).format(TIME_FORMAT);
            } catch (DateTimeParseException ignoredAgain) {
                return raw;
            }
        }
    }

    private record DateRange(LocalDate start, LocalDate end) {
    }

    private record StatusFilter(int mode, String value) {
    }

    private record CanonicalName(String id, String name, long useCount) {
        private CanonicalName moreCommon(CanonicalName other) {
            if (other.useCount > this.useCount) {
                return other;
            }
            if (other.useCount == this.useCount
                    && other.name.compareToIgnoreCase(this.name) < 0) {
                return other;
            }
            return this;
        }
    }

    private record StatusAccumulator(
            String key,
            String value,
            String label,
            Category category,
            long count) {

        private StatusAccumulator merge(StatusAccumulator other) {
            return new StatusAccumulator(
                    key,
                    value,
                    label,
                    category,
                    count + other.count);
        }
    }
}
