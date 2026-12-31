package com.attendance.management.service;

import com.attendance.management.dto.NightHaltFilterOptionsDto;
import com.attendance.management.dto.NightHaltPageResponse;
import com.attendance.management.dto.NightHaltRowDto;
import com.attendance.management.entity.UserDetails;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.AttendanceRepository;
import com.attendance.management.repository.UserDetailsRepository;
import com.attendance.management.repository.projection.NightHaltRecordProjection;
import com.attendance.management.security.WorkspaceAccessContext;
import com.attendance.management.security.WorkspaceScopeFilter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

@Service
@Transactional(readOnly = true)
public class NightHaltService {

    private static final int MAX_PAGE_SIZE = 200;
    private static final long MAX_RANGE_DAYS = 62;
    private static final long CACHE_TTL_MILLIS = 5 * 60 * 1000L;
    private static final int MAX_CACHED_PERIODS = 8;

    private static final Comparator<String> TEXT_ORDER =
            Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER);

    private final AttendanceRepository repository;
    private final UserDetailsRepository userDetailsRepository;
    private final Object cacheLock = new Object();
    private final Map<String, CachedPeriod> cache =
            new LinkedHashMap<>(16, 0.75f, true);

    public NightHaltService(AttendanceRepository repository,
                            UserDetailsRepository userDetailsRepository) {
        this.repository = repository;
        this.userDetailsRepository = userDetailsRepository;
    }

    public NightHaltPageResponse getNightHalts(
            String squad,
            String territory,
            String fot,
            String userId,
            String name,
            LocalDate startDate,
            LocalDate endDate,
            int page,
            int size) {

        WorkspaceScopeFilter.activateAttendanceCurrent();
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        DateRange range = resolveRange(startDate, endDate);
        PeriodData period = loadPeriod(range);

        String squadFilter = blankToNull(squad);
        String territoryFilter = blankToNull(territory);
        String fotFilter = blankToNull(fot);
        String userIdFilter = blankToNull(userId);
        String nameFilter = blankToNull(name);

        List<NightHaltRowDto> filtered = period.rows().stream()
                .filter(row -> contains(row.squadName(), squadFilter))
                .filter(row -> contains(row.territoryName(), territoryFilter))
                .filter(row -> contains(row.fotName(), fotFilter))
                .filter(row -> contains(row.userId(), userIdFilter))
                .filter(row -> contains(row.employeeName(), nameFilter))
                .sorted(Comparator
                        .comparing(NightHaltRowDto::squadName, TEXT_ORDER)
                        .thenComparing(NightHaltRowDto::territoryName, TEXT_ORDER)
                        .thenComparing(NightHaltRowDto::fotName, TEXT_ORDER)
                        .thenComparing(NightHaltRowDto::employeeName, TEXT_ORDER)
                        .thenComparing(NightHaltRowDto::userId, TEXT_ORDER))
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0
                ? 0
                : (int) Math.ceil(totalElements / (double) safeSize);
        int fromIndex = Math.min(safePage * safeSize, filtered.size());
        int toIndex = Math.min(fromIndex + safeSize, filtered.size());
        List<NightHaltRowDto> content = filtered.subList(fromIndex, toIndex);

        long employeesWithHalts = filtered.stream()
                .filter(row -> row.nightHaltDays() > 0)
                .count();
        long totalHaltDays = filtered.stream()
                .mapToLong(NightHaltRowDto::nightHaltDays)
                .sum();

        return new NightHaltPageResponse(
                range.start(),
                range.end(),
                content,
                safePage,
                safeSize,
                totalElements,
                totalPages,
                safePage == 0,
                totalPages == 0 || safePage >= totalPages - 1,
                employeesWithHalts,
                totalHaltDays,
                new NightHaltFilterOptionsDto(
                        period.squads(),
                        period.territories(),
                        period.fots()));
    }

    private PeriodData loadPeriod(DateRange range) {
        String key = WorkspaceAccessContext.current().cacheKey()
                + "|" + range.start() + "|" + range.end();
        synchronized (cacheLock) {
            CachedPeriod cached = cache.get(key);
            if (cached != null && System.currentTimeMillis() < cached.expiresAt()) {
                return cached.data();
            }
            if (cached != null) {
                cache.remove(key);
            }
        }

        List<NightHaltRecordProjection> records = repository.findNightHaltRows(
                range.start().toString(),
                range.end().toString());
        PeriodData data = aggregate(records);

        synchronized (cacheLock) {
            cache.put(key, new CachedPeriod(
                    data,
                    System.currentTimeMillis() + CACHE_TTL_MILLIS));
            while (cache.size() > MAX_CACHED_PERIODS) {
                String oldest = cache.keySet().iterator().next();
                cache.remove(oldest);
            }
        }
        return data;
    }

    private PeriodData aggregate(List<NightHaltRecordProjection> records) {
        Map<String, EmployeeNightHalt> employees = new LinkedHashMap<>();
        TreeSet<String> squads = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        TreeSet<String> territories = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        TreeSet<String> fots = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        for (NightHaltRecordProjection record : records) {
            String userId = blankToNull(record.getUserId());
            if (userId == null) {
                continue;
            }

            EmployeeNightHalt employee = employees.computeIfAbsent(
                    userId,
                    key -> new EmployeeNightHalt(userId));
            employee.apply(record);

            addOption(squads, record.getSquadName());
            addOption(territories, record.getTerritoryName());
            addOption(fots, record.getFotName());
        }

        Map<String, String> roles = loadRoles(employees.keySet());
        List<NightHaltRowDto> rows = employees.values().stream()
                .map(employee -> employee.toDto(roles.get(employee.userId)))
                .toList();

        return new PeriodData(
                rows,
                List.copyOf(squads),
                List.copyOf(territories),
                List.copyOf(fots));
    }

    private Map<String, String> loadRoles(java.util.Collection<String> userIds) {
        Map<String, String> roles = new java.util.HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return roles;
        }
        for (UserDetails user : userDetailsRepository.findByUserNameIn(userIds)) {
            String id = blankToNull(user.getUserName());
            String role = blankToNull(user.getRoleName());
            if (id != null && role != null) {
                roles.put(id, role);
            }
        }
        return roles;
    }

    private void addOption(TreeSet<String> options, String value) {
        String normalized = blankToNull(value);
        if (normalized != null) {
            options.add(normalized);
        }
    }

    private DateRange resolveRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null && endDate == null) {
            LocalDate latest = parseDate(repository.findLatestDate());
            if (latest == null) {
                latest = LocalDate.now();
            }
            return new DateRange(latest.minusDays(6), latest);
        }
        LocalDate start = startDate != null ? startDate : endDate;
        LocalDate end = endDate != null ? endDate : startDate;
        if (start.isAfter(end)) {
            throw new InvalidFilterException("startDate must be on or before endDate.");
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_RANGE_DAYS) {
            throw new InvalidFilterException("The night-halt range cannot exceed 62 days.");
        }
        return new DateRange(start, end);
    }

    private boolean contains(String value, String filter) {
        if (filter == null) {
            return true;
        }
        return value != null
                && value.toLowerCase(Locale.ROOT).contains(filter.toLowerCase(Locale.ROOT));
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        String datePart = trimmed.length() >= 10 ? trimmed.substring(0, 10) : trimmed;
        try {
            return LocalDate.parse(datePart);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record DateRange(LocalDate start, LocalDate end) {
    }

    private record CachedPeriod(PeriodData data, long expiresAt) {
    }

    private record PeriodData(
            List<NightHaltRowDto> rows,
            List<String> squads,
            List<String> territories,
            List<String> fots) {
    }

    private static final class EmployeeNightHalt {
        private final String userId;
        private final TreeSet<LocalDate> haltDates = new TreeSet<>();
        private String employeeName;
        private String unitName;
        private String squadName;
        private String territoryName;
        private String fotName;

        private EmployeeNightHalt(String userId) {
            this.userId = userId;
        }

        private void apply(NightHaltRecordProjection record) {
            employeeName = prefer(employeeName, record.getEmployeeName());
            unitName = prefer(unitName, record.getUnitName());
            squadName = prefer(squadName, record.getSquadName());
            territoryName = prefer(territoryName, record.getTerritoryName());
            fotName = prefer(fotName, record.getFotName());

            if (isNightHalt(record.getNightHalt())) {
                LocalDate date = parseDate(record.getAttendanceDate());
                if (date != null) {
                    haltDates.add(date);
                }
            }
        }

        private NightHaltRowDto toDto(String roleName) {
            String displayName = employeeName == null ? userId : employeeName;
            return new NightHaltRowDto(
                    userId,
                    displayName,
                    unitName,
                    squadName,
                    territoryName,
                    fotName,
                    roleName,
                    haltDates.size(),
                    new ArrayList<>(haltDates));
        }

        private static String prefer(String current, String candidate) {
            String normalized = candidate == null ? null : candidate.trim();
            return normalized == null || normalized.isEmpty() ? current : normalized;
        }

        private static boolean isNightHalt(String value) {
            if (value == null) {
                return false;
            }
            String normalized = value.trim();
            if (normalized.isEmpty()) {
                return false;
            }
            try {
                return Double.parseDouble(normalized) != 0;
            } catch (NumberFormatException ex) {
                return true;
            }
        }

        private static LocalDate parseDate(String value) {
            if (value == null || value.isBlank()) {
                return null;
            }
            String trimmed = value.trim();
            String datePart = trimmed.length() >= 10 ? trimmed.substring(0, 10) : trimmed;
            try {
                return LocalDate.parse(datePart);
            } catch (DateTimeParseException ex) {
                return null;
            }
        }
    }
}
