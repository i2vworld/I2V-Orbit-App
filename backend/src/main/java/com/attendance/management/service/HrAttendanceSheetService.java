package com.attendance.management.service;

import com.attendance.management.dto.HrAttendanceSheetDto;
import com.attendance.management.dto.HrSheetDayDto;
import com.attendance.management.dto.HrSheetEmployeeDto;
import com.attendance.management.entity.LeaveRecord;
import com.attendance.management.entity.UserDetails;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.AttendanceRepository;
import com.attendance.management.repository.LeaveRepository;
import com.attendance.management.repository.UserDetailsRepository;
import com.attendance.management.repository.projection.AttendanceSheetRowProjection;
import com.attendance.management.security.WorkspaceScopeFilter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Builds the HR monthly attendance sheet payload: one row per employee,
 * one status cell per calendar day, approved leave overlays and employee
 * directory metadata (GreytHR id, DOJ, role, status and resignation date).
 *
 * Read-only and scoped by the same attendance permissions as the HR view.
 */
@Service
@Transactional(readOnly = true)
public class HrAttendanceSheetService {

    private static final int MAX_RANGE_DAYS = 92;
    private static final ZoneOffset IST = ZoneOffset.ofHoursMinutes(5, 30);
    private static final DateTimeFormatter LEGACY_DATE =
            DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final Set<Integer> APPROVED_LEAVE_STATUSES = Set.of(1, 2, 3);

    private final AttendanceRepository attendanceRepository;
    private final UserDetailsRepository userDetailsRepository;
    private final LeaveRepository leaveRepository;

    public HrAttendanceSheetService(AttendanceRepository attendanceRepository,
                                    UserDetailsRepository userDetailsRepository,
                                    LeaveRepository leaveRepository) {
        this.attendanceRepository = attendanceRepository;
        this.userDetailsRepository = userDetailsRepository;
        this.leaveRepository = leaveRepository;
    }

    public HrAttendanceSheetDto getSheet(LocalDate startDate, LocalDate endDate) {
        WorkspaceScopeFilter.activateAttendanceCurrent();
        DateRange range = resolveRange(startDate, endDate);
        List<LocalDate> dates = enumerateDates(range);
        List<HrSheetDayDto> days = dates.stream()
                .map(date -> new HrSheetDayDto(
                        date.toString(),
                        date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                        date.getDayOfMonth(),
                        date.getDayOfWeek() == DayOfWeek.SUNDAY,
                        date.toString().substring(0, 7)))
                .toList();

        Map<String, UserMeta> directory = loadDirectory();
        LeaveData leaveData = loadApprovedLeaves(range);
        Map<String, EmployeeBuilder> builders = new LinkedHashMap<>();

        List<AttendanceSheetRowProjection> rows = attendanceRepository.findAttendanceSheetRows(
                range.start().toString(), range.end().toString());
        for (AttendanceSheetRowProjection row : rows) {
            String rawUserId = normalize(row.getUserId());
            if (rawUserId == null) {
                continue;
            }
            LocalDate date = parseDate(row.getAttendanceDate());
            if (date == null || date.isBefore(range.start()) || date.isAfter(range.end())) {
                continue;
            }
            String key = rawUserId.toLowerCase(Locale.ROOT);
            EmployeeBuilder builder = builders.computeIfAbsent(key, ignored -> new EmployeeBuilder(rawUserId));
            builder.acceptRow(row, date);
        }

        List<HrSheetEmployeeDto> employees = new ArrayList<>();
        for (Map.Entry<String, EmployeeBuilder> entry : builders.entrySet()) {
            String key = entry.getKey();
            EmployeeBuilder builder = entry.getValue();
            UserMeta meta = directory.get(key);
            Set<LocalDate> leaveDates = leaveData.datesByUser().getOrDefault(key, Set.of());

            List<String> daily = new ArrayList<>(dates.size());
            int halfDays = 0;
            int absentDays = 0;
            for (LocalDate date : dates) {
                String rawStatus = builder.statusByDate.get(date);
                String code = attendanceCode(rawStatus);
                if (leaveDates.contains(date) && (code.isEmpty() || "A".equals(code))) {
                    code = "L";
                }
                if (code.isEmpty()) {
                    code = date.getDayOfWeek() == DayOfWeek.SUNDAY ? "OFF" : "NM";
                }
                if ("H".equals(code)) {
                    halfDays += 1;
                } else if ("A".equals(code)) {
                    absentDays += 1;
                }
                daily.add(code);
            }

            Set<LocalDate> payableDates = new HashSet<>(builder.presentDates);
            payableDates.addAll(leaveDates);
            int approvedLeaves = leaveDates.size();
            int payableDays = Math.min(dates.size(), payableDates.size());

            String name = meta != null && meta.displayName() != null && !meta.displayName().isBlank()
                    ? meta.displayName()
                    : (builder.attendanceName != null ? builder.attendanceName : builder.userId);
            String role = meta != null && meta.role() != null && !meta.role().isBlank()
                    ? meta.role()
                    : leaveData.rolesByUser().getOrDefault(key, "");
            String employeeStatus = meta == null ? "" : (meta.active() ? "Active" : "Inactive");

            employees.add(new HrSheetEmployeeDto(
                    builder.userId,
                    meta == null ? "" : nullToEmpty(meta.greytHR()),
                    name,
                    meta == null ? null : meta.dateOfJoining(),
                    firstNonBlank(builder.unitName, meta == null ? null : meta.unitName()),
                    firstNonBlank(builder.squadName, meta == null ? null : meta.squadName()),
                    firstNonBlank(builder.territoryName, meta == null ? null : meta.territoryName()),
                    firstNonBlank(builder.fotName, meta == null ? null : meta.fotName()),
                    role,
                    employeeStatus,
                    meta == null ? null : meta.dateOfResignOrBreak(),
                    List.copyOf(daily),
                    builder.presentDates.size(),
                    builder.fullDayDates.size(),
                    halfDays,
                    absentDays,
                    approvedLeaves,
                    payableDays,
                    builder.nightHaltDates.size(),
                    Math.round(builder.travelledKms * 100.0) / 100.0));
        }

        employees.sort(Comparator
                .comparing((HrSheetEmployeeDto employee) -> nullToEmpty(employee.unitName()),
                        String.CASE_INSENSITIVE_ORDER)
                .thenComparing(employee -> nullToEmpty(employee.squadName()), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(employee -> nullToEmpty(employee.territoryName()), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(employee -> nullToEmpty(employee.fotName()), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(HrSheetEmployeeDto::employeeName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(HrSheetEmployeeDto::userId, String.CASE_INSENSITIVE_ORDER));

        int sundays = (int) dates.stream().filter(date -> date.getDayOfWeek() == DayOfWeek.SUNDAY).count();
        return new HrAttendanceSheetDto(
                range.start(), range.end(), dates.size(), sundays, days, employees);
    }

    private DateRange resolveRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null && endDate == null) {
            LocalDate latest = parseDate(attendanceRepository.findLatestDate());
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
                    "The attendance sheet range cannot exceed " + MAX_RANGE_DAYS + " days.");
        }
        return new DateRange(start, end);
    }

    private List<LocalDate> enumerateDates(DateRange range) {
        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate date = range.start(); !date.isAfter(range.end()); date = date.plusDays(1)) {
            dates.add(date);
        }
        return dates;
    }

    private Map<String, UserMeta> loadDirectory() {
        Map<String, UserMeta> directory = new HashMap<>();
        for (UserDetails row : userDetailsRepository.findAll()) {
            String userName = normalize(row.getUserName());
            if (userName == null) {
                continue;
            }
            String key = userName.toLowerCase(Locale.ROOT);
            UserMeta meta = directory.get(key);
            if (meta == null) {
                directory.put(key, new UserMeta(row));
            } else {
                meta.merge(row);
            }
        }
        return directory;
    }

    private LeaveData loadApprovedLeaves(DateRange range) {
        Map<String, Set<LocalDate>> datesByUser = new HashMap<>();
        Map<String, String> rolesByUser = new HashMap<>();
        for (LeaveRecord leave : leaveRepository.findAll()) {
            int status = parseInteger(leave.getStatusCode(), -1);
            if (!APPROVED_LEAVE_STATUSES.contains(status)) {
                continue;
            }
            String userId = normalize(leave.getUserId());
            if (userId == null) {
                continue;
            }
            String key = userId.toLowerCase(Locale.ROOT);
            String role = normalize(leave.getRoleName());
            if (role != null) {
                rolesByUser.putIfAbsent(key, role);
            }
            LocalDate from = parseLeaveDate(leave.getFromDate());
            LocalDate to = parseLeaveDate(leave.getToDate());
            if (from == null || to == null || to.isBefore(from)) {
                continue;
            }
            LocalDate start = from.isBefore(range.start()) ? range.start() : from;
            LocalDate end = to.isAfter(range.end()) ? range.end() : to;
            for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
                datesByUser.computeIfAbsent(key, ignored -> new HashSet<>()).add(date);
            }
        }
        return new LeaveData(datesByUser, rolesByUser);
    }

    private static String attendanceCode(String rawStatus) {
        String status = normalize(rawStatus);
        if (status == null) {
            return "";
        }
        return switch (status.toLowerCase(Locale.ROOT)) {
            case "fullday", "present", "startedwork" -> "P";
            case "halfday" -> "H";
            case "absent" -> "A";
            default -> "";
        };
    }

    private static int statusPriority(String rawStatus) {
        String status = normalize(rawStatus);
        if (status == null) {
            return -1;
        }
        return switch (status.toLowerCase(Locale.ROOT)) {
            case "fullday" -> 4;
            case "present" -> 3;
            case "halfday" -> 2;
            case "startedwork" -> 1;
            case "absent" -> 0;
            default -> -1;
        };
    }

    private static boolean isPresentStatus(String rawStatus) {
        String status = normalize(rawStatus);
        if (status == null) {
            return false;
        }
        String lower = status.toLowerCase(Locale.ROOT);
        return lower.equals("fullday")
                || lower.equals("present")
                || lower.equals("halfday")
                || lower.equals("startedwork");
    }

    private static boolean isFullDayStatus(String rawStatus) {
        String status = normalize(rawStatus);
        return status != null && status.equalsIgnoreCase("fullday");
    }

    private static boolean isNightHalt(String raw) {
        String value = normalize(raw);
        return value != null && !value.equalsIgnoreCase("0")
                && !value.equalsIgnoreCase("false")
                && !value.equalsIgnoreCase("no");
    }

    private static double parseKilometres(String raw) {
        String value = normalize(raw);
        if (value == null) {
            return 0;
        }
        try {
            double parsed = Double.parseDouble(value.replace(',', '.'));
            return Double.isFinite(parsed) && parsed > 0 ? parsed : 0;
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static LocalDate parseDate(String raw) {
        String value = normalize(raw);
        if (value == null || value.startsWith("0001-")) {
            return null;
        }
        try {
            return LocalDate.parse(value.length() >= 10 ? value.substring(0, 10) : value);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static LocalDate parseLeaveDate(String raw) {
        String value = normalize(raw);
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value, LEGACY_DATE);
        } catch (DateTimeParseException ex) {
            return parseDate(value);
        }
    }

    private static LocalDate parseDirectoryDate(String raw) {
        String value = normalize(raw);
        if (value == null || value.length() < 10 || value.startsWith("0001-01-01")) {
            return null;
        }
        try {
            String normalized = value.replaceFirst("([+-]\\d{2})(\\d{2})$", "$1:$2");
            OffsetDateTime parsed = OffsetDateTime.parse(normalized);
            return parsed.atZoneSameInstant(IST).toLocalDate();
        } catch (RuntimeException ex) {
            try {
                return LocalDate.parse(value.substring(0, 10));
            } catch (RuntimeException ignored) {
                return null;
            }
        }
    }

    private static int parseInteger(String raw, int fallback) {
        String value = normalize(raw);
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static boolean parseActive(String raw) {
        String value = normalize(raw);
        return value != null
                && (value.equals("1") || value.equalsIgnoreCase("true") || value.equalsIgnoreCase("yes"));
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String firstNonBlank(String first, String second) {
        String normalizedFirst = normalize(first);
        return normalizedFirst != null ? normalizedFirst : nullToEmpty(normalize(second));
    }

    private record DateRange(LocalDate start, LocalDate end) {
    }

    private record LeaveData(
            Map<String, Set<LocalDate>> datesByUser,
            Map<String, String> rolesByUser) {
    }

    private static final class EmployeeBuilder {
        private final String userId;
        private String attendanceName;
        private String unitName;
        private String squadName;
        private String territoryName;
        private String fotName;
        private final Map<LocalDate, String> statusByDate = new HashMap<>();
        private final Map<LocalDate, Integer> priorityByDate = new HashMap<>();
        private final Set<LocalDate> presentDates = new HashSet<>();
        private final Set<LocalDate> fullDayDates = new HashSet<>();
        private final Set<LocalDate> nightHaltDates = new HashSet<>();
        private double travelledKms;

        private EmployeeBuilder(String userId) {
            this.userId = userId;
        }

        private void acceptRow(AttendanceSheetRowProjection row, LocalDate date) {
            String name = normalize(row.getEmployeeName());
            if (name != null) {
                if (attendanceName == null || name.length() > attendanceName.length()) {
                    attendanceName = name;
                }
            }
            unitName = firstNonBlankValue(unitName, row.getUnitName());
            squadName = firstNonBlankValue(squadName, row.getSquadName());
            territoryName = firstNonBlankValue(territoryName, row.getTerritoryName());
            fotName = firstNonBlankValue(fotName, row.getFotName());

            String rawStatus = row.getAttendanceStatus();
            int priority = statusPriority(rawStatus);
            if (priority >= 0) {
                int current = priorityByDate.getOrDefault(date, Integer.MIN_VALUE);
                if (priority > current) {
                    priorityByDate.put(date, priority);
                    statusByDate.put(date, rawStatus);
                }
                if (isPresentStatus(rawStatus)) {
                    presentDates.add(date);
                }
                if (isFullDayStatus(rawStatus)) {
                    fullDayDates.add(date);
                }
            }
            if (isNightHalt(row.getNightHalt())) {
                nightHaltDates.add(date);
            }
            travelledKms += parseKilometres(row.getApprovedKilometers());
        }

        private static String firstNonBlankValue(String current, String candidate) {
            if (current != null && !current.isBlank()) {
                return current;
            }
            return normalize(candidate);
        }
    }

    private static final class UserMeta {
        private String fullName;
        private String role;
        private String greytHR;
        private String unitName;
        private String squadName;
        private String territoryName;
        private String fotName;
        private LocalDate dateOfJoining;
        private LocalDate dateOfResignOrBreak;
        private boolean active;

        private UserMeta(UserDetails row) {
            merge(row);
        }

        private void merge(UserDetails row) {
            String first = normalize(row.getFirstName());
            String last = normalize(row.getLastName());
            if (last != null && last.equalsIgnoreCase("I")) {
                last = null;
            }
            String candidateName = first == null
                    ? last
                    : (last == null ? first : first + " " + last);
            if (candidateName != null
                    && (fullName == null || candidateName.length() > fullName.length())) {
                fullName = candidateName;
            }
            if (role == null) {
                role = normalize(row.getRoleName());
            }
            if (greytHR == null) {
                greytHR = normalize(row.getGreytHR());
            }
            if (unitName == null) {
                unitName = normalize(row.getUnitName());
            }
            if (squadName == null) {
                squadName = normalize(row.getSquadName());
            }
            if (territoryName == null) {
                territoryName = normalize(row.getTerritoryName());
            }
            if (fotName == null) {
                fotName = normalize(row.getFotName());
            }
            if (dateOfJoining == null) {
                dateOfJoining = parseDirectoryDate(row.getDateOfJoining());
            }
            if (dateOfResignOrBreak == null) {
                dateOfResignOrBreak = parseDirectoryDate(row.getDateOfResignOrBreak());
            }
            if (parseActive(row.getActive())) {
                active = true;
            }
        }

        private String displayName() {
            return fullName;
        }

        private String role() {
            return role;
        }

        private String greytHR() {
            return greytHR;
        }

        private String unitName() {
            return unitName;
        }

        private String squadName() {
            return squadName;
        }

        private String territoryName() {
            return territoryName;
        }

        private String fotName() {
            return fotName;
        }

        private LocalDate dateOfJoining() {
            return dateOfJoining;
        }

        private LocalDate dateOfResignOrBreak() {
            return dateOfResignOrBreak;
        }

        private boolean active() {
            return active;
        }
    }
}
