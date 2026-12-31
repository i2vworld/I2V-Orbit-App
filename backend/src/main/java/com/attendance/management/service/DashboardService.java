package com.attendance.management.service;

import com.attendance.management.dto.AttendanceTrendPointDto;
import com.attendance.management.dto.FieldOpsSummaryDto;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.DashboardRepository;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceAccessContext;
import com.attendance.management.security.WorkspaceScopeFilter;
import com.fasterxml.jackson.databind.JavaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;

/**
 * Small read-only aggregates for the Home dashboard. Results are scoped to the
 * signed-in workspace using the same reporting relationships as the rest of
 * the API and cached through the shared snapshot cache.
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    private static final int MAX_TREND_DAYS = 92;
    private static final int MAX_FIELD_OPS_DAYS = 366;
    private static final String KEY_SEPARATOR = "\u001f";

    private final DashboardRepository repository;
    private final AttendanceStatusClassifier classifier;
    private final SnapshotCache snapshotCache;
    private final JavaType trendListType;
    private final JavaType fieldOpsType;

    public DashboardService(
            DashboardRepository repository,
            AttendanceStatusClassifier classifier,
            SnapshotCache snapshotCache) {
        this.repository = repository;
        this.classifier = classifier;
        this.snapshotCache = snapshotCache;
        this.trendListType = snapshotCache.type(List.class, AttendanceTrendPointDto.class);
        this.fieldOpsType = snapshotCache.type(FieldOpsSummaryDto.class);
    }

    public List<AttendanceTrendPointDto> attendanceTrend(LocalDate startDate, LocalDate endDate) {
        WorkspaceScopeFilter.activateCurrent();
        LocalDate start = startDate;
        LocalDate end = endDate;
        if (start == null && end == null) {
            end = LocalDate.now();
            start = end.minusDays(55);
        } else if (start == null) {
            start = end;
        } else if (end == null) {
            end = start;
        }
        if (start.isAfter(end)) {
            throw new InvalidFilterException("startDate must be on or before endDate.");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_TREND_DAYS) {
            throw new InvalidFilterException(
                    "The dashboard trend range cannot be longer than " + MAX_TREND_DAYS + " days.");
        }

        WorkspaceAccess access = WorkspaceAccessContext.current();
        Collection<String> allowedUsers = access.allEmployees() ? null : access.visibleUserNames();
        String key = String.join(KEY_SEPARATOR,
                "dashboard-attendance-trend-v2",
                access.cacheKey(),
                start.toString(),
                end.toString());
        final LocalDate rangeStart = start;
        final LocalDate rangeEnd = end;
        return snapshotCache.get(
                key,
                trendListType,
                () -> repository.findAttendanceTrend(
                        rangeStart.toString(),
                        rangeEnd.toString(),
                        classifier.presentStatusesLower(),
                        classifier.absentStatusLower(),
                        allowedUsers),
                true);
    }

    public FieldOpsSummaryDto fieldOps(LocalDate startDate, LocalDate endDate) {
        WorkspaceScopeFilter.activateCurrent();
        LocalDate start = startDate;
        LocalDate end = endDate;
        if (start == null && end == null) {
            end = LocalDate.now();
            start = end;
        } else if (start == null) {
            start = end;
        } else if (end == null) {
            end = start;
        }
        if (start.isAfter(end)) {
            throw new InvalidFilterException("startDate must be on or before endDate.");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_FIELD_OPS_DAYS) {
            throw new InvalidFilterException(
                    "The field operations range cannot be longer than " + MAX_FIELD_OPS_DAYS + " days.");
        }

        WorkspaceAccess access = WorkspaceAccessContext.current();
        Collection<String> allowedUsers = access.allEmployees() ? null : access.visibleUserNames();
        String key = String.join(KEY_SEPARATOR,
                "dashboard-field-ops-v1",
                access.cacheKey(),
                start.toString(),
                end.toString());
        final LocalDate rangeStart = start;
        final LocalDate rangeEnd = end;
        return snapshotCache.get(
                key,
                fieldOpsType,
                () -> {
                    long[] counts = repository.findFieldOpsCounts(
                            rangeStart.toString(), rangeEnd.toString(), allowedUsers);
                    return new FieldOpsSummaryDto(
                            rangeStart.toString(),
                            rangeEnd.toString(),
                            counts[0],
                            counts[1]);
                },
                true);
    }
}
