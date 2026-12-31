package com.attendance.management.service;

import com.attendance.management.dto.EmployeeStatsDto;
import com.attendance.management.dto.EmployeeStatsPageDto;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.AttendanceRepository;
import com.attendance.management.repository.projection.EmployeeStatsProjection;
import com.attendance.management.repository.projection.KilometresProjection;
import com.attendance.management.security.WorkspaceScopeFilter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Per-employee aggregates behind the HR and Admin attendance views.
 *
 * Read-only: every value is derived from dbo.Attendence for the requested
 * period. The period is capped because the legacy heap has no indexes and a
 * very wide range would turn into a full-table scan.
 */
@Service
@Transactional(readOnly = true)
public class EmployeeStatsService {

    private static final int MAX_RANGE_DAYS = 92;

    private final AttendanceRepository repository;
    private final AttendanceStatusClassifier classifier;

    public EmployeeStatsService(AttendanceRepository repository,
                                AttendanceStatusClassifier classifier) {
        this.repository = repository;
        this.classifier = classifier;
    }

    public EmployeeStatsPageDto getEmployeeStats(LocalDate startDate, LocalDate endDate) {
        WorkspaceScopeFilter.activateAttendanceCurrent();
        DateRange range = resolveRange(startDate, endDate);

        List<EmployeeStatsProjection> projections = repository.findEmployeeStats(
                range.start().toString(),
                range.end().toString(),
                classifier.presentStatusesLower());

        Map<String, Double> kilometresByUser = new LinkedHashMap<>();
        for (KilometresProjection row : repository.findTravelledKilometres(
                range.start().toString(), range.end().toString())) {
            String userId = normalize(row.getUserId());
            if (userId == null) {
                continue;
            }
            kilometresByUser.merge(userId, parseKilometres(row.getKilometres()), Double::sum);
        }

        List<EmployeeStatsDto> employees = new ArrayList<>();
        long totalNightHalts = 0;
        for (EmployeeStatsProjection row : projections) {
            String userId = normalize(row.getUserId());
            if (userId == null) {
                continue;
            }
            long nightHalts = row.getNightHalts() == null ? 0 : row.getNightHalts();
            totalNightHalts += nightHalts;
            employees.add(new EmployeeStatsDto(
                    userId,
                    display(row.getEmployeeName(), userId),
                    normalize(row.getUnitName()),
                    normalize(row.getSquadName()),
                    normalize(row.getTerritoryName()),
                    normalize(row.getFotName()),
                    normalize(row.getCountryName()),
                    row.getPresentDays() == null ? 0 : row.getPresentDays(),
                    row.getFullDays() == null ? 0 : row.getFullDays(),
                    nightHalts,
                    Math.round(kilometresByUser.getOrDefault(userId, 0.0) * 100.0) / 100.0));
        }

        employees.sort(Comparator.comparing(EmployeeStatsDto::userId, String.CASE_INSENSITIVE_ORDER));

        int periodDays = (int) ChronoUnit.DAYS.between(range.start(), range.end()) + 1;
        return new EmployeeStatsPageDto(
                range.start(),
                range.end(),
                periodDays,
                countSundays(range.start(), range.end()),
                totalNightHalts,
                employees.size(),
                employees);
    }

    private DateRange resolveRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null && endDate == null) {
            LocalDate latest = parseDate(repository.findLatestDate());
            if (latest == null) {
                throw new InvalidFilterException("The attendance table has no dated records.");
            }
            return new DateRange(latest, latest);
        }
        LocalDate start = startDate != null ? startDate : endDate;
        LocalDate end = endDate != null ? endDate : startDate;
        if (start.isAfter(end)) {
            throw new InvalidFilterException("startDate must be on or before endDate.");
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_RANGE_DAYS) {
            throw new InvalidFilterException(
                    "The attendance statistics range cannot exceed " + MAX_RANGE_DAYS + " days.");
        }
        return new DateRange(start, end);
    }

    private int countSundays(LocalDate start, LocalDate end) {
        int sundays = 0;
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            if (day.getDayOfWeek() == DayOfWeek.SUNDAY) {
                sundays += 1;
            }
        }
        return sundays;
    }

    /** The legacy kilometer columns are nvarchar text such as "160.0". */
    private double parseKilometres(String raw) {
        if (raw == null) {
            return 0;
        }
        String value = raw.trim().replace(',', '.');
        if (value.isEmpty()) {
            return 0;
        }
        try {
            double parsed = Double.parseDouble(value);
            return Double.isFinite(parsed) && parsed > 0 ? parsed : 0;
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String display(String value, String fallback) {
        String normalized = normalize(value);
        return normalized == null ? fallback : normalized;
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

    private record DateRange(LocalDate start, LocalDate end) {
    }
}
