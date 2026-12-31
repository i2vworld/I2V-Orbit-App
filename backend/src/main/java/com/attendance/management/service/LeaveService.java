package com.attendance.management.service;

import com.attendance.management.dto.LeaveDto;
import com.attendance.management.dto.LeaveFilterOptionsDto;
import com.attendance.management.dto.LeaveNotificationDto;
import com.attendance.management.dto.LeaveNotificationResponseDto;
import com.attendance.management.dto.LeavePageResponse;
import com.attendance.management.dto.LeaveStatsDto;
import com.attendance.management.entity.LeaveRecord;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.LeaveRepository;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceAccessContext;
import com.attendance.management.security.WorkspaceRole;
import com.attendance.management.security.WorkspaceScopeFilter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

@Service
@Transactional(readOnly = true)
public class LeaveService {

    private static final int MAX_PAGE_SIZE = 200;
    private static final DateTimeFormatter LEGACY_DATE =
            DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final Map<Integer, String> STATUS_LABELS = Map.of(
            0, "Not approved",
            1, "Supervisor Approved",
            2, "OM Approved",
            3, "Finance Approved",
            4, "Rejected");

    private static final Comparator<LeaveDto> LEAVE_ORDER = Comparator
            .comparing(LeaveDto::fromDate, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(LeaveDto::toDate, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(LeaveDto::id, Comparator.nullsLast(Comparator.reverseOrder()));

    private final LeaveRepository repository;

    public LeaveService(LeaveRepository repository) {
        this.repository = repository;
    }

    public LeavePageResponse getLeaves(
            String unit,
            String squad,
            String territory,
            String fot,
            String role,
            String purpose,
            String userId,
            String employeeName,
            String approvedBy,
            Integer status,
            LocalDate startDate,
            LocalDate endDate,
            LocalDate approvedDate,
            int page,
            int size) {

        WorkspaceAccess access = WorkspaceAccessContext.current();
        if (access.role() == WorkspaceRole.OPERATIONS_MANAGER) {
            // Operations Managers approve field leave across squads; the
            // directory does not map them to individual field teams.
            WorkspaceScopeFilter.deactivateCurrent();
        } else {
            WorkspaceScopeFilter.activateAttendanceCurrent();
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new InvalidFilterException("startDate must be on or before endDate.");
        }

        String unitFilter = blankToNull(unit);
        String squadFilter = blankToNull(squad);
        String territoryFilter = blankToNull(territory);
        String fotFilter = blankToNull(fot);
        String roleFilter = blankToNull(role);
        String purposeFilter = blankToNull(purpose);
        String userIdFilter = blankToNull(userId);
        String employeeNameFilter = blankToNull(employeeName);
        String approvedByFilter = blankToNull(approvedBy);

        List<LeaveDto> all = repository.findAll().stream()
                .map(this::toDto)
                .toList();

        List<LeaveDto> base = all.stream()
                .filter(leave -> matches(leave.unitName(), unitFilter))
                .filter(leave -> matches(leave.squadName(), squadFilter))
                .filter(leave -> matches(leave.territoryName(), territoryFilter))
                .filter(leave -> matches(leave.fotName(), fotFilter))
                .filter(leave -> matches(leave.roleName(), roleFilter))
                .filter(leave -> matches(leave.purpose(), purposeFilter))
                .filter(leave -> contains(leave.userId(), userIdFilter))
                .filter(leave -> contains(leave.employeeName(), employeeNameFilter))
                .filter(leave -> containsAny(approvedByFilter,
                        leave.approvedById(), leave.approvedByName()))
                .filter(leave -> overlaps(leave, startDate, endDate))
                .filter(leave -> approvedDate == null
                        || approvedDate.equals(leave.approvedDate()))
                .toList();

        LeaveStatsDto stats = buildStats(base);

        List<LeaveDto> filtered = status == null
                ? base
                : base.stream()
                        .filter(leave -> leave.statusCode() == status)
                        .toList();

        List<LeaveDto> sorted = filtered.stream().sorted(LEAVE_ORDER).toList();
        long totalElements = sorted.size();
        int totalPages = totalElements == 0
                ? 0
                : (int) Math.ceil(totalElements / (double) safeSize);
        int fromIndex = Math.min(safePage * safeSize, sorted.size());
        int toIndex = Math.min(fromIndex + safeSize, sorted.size());
        List<LeaveDto> content = sorted.subList(fromIndex, toIndex);

        return new LeavePageResponse(
                content,
                safePage,
                safeSize,
                totalElements,
                totalPages,
                safePage == 0,
                totalPages == 0 || safePage >= totalPages - 1,
                stats,
                buildOptions(all));
    }

    /**
     * Pending leave alerts routed to the right approver:
     * Supervisors see their team's new requests, Operations Managers see field
     * officer requests waiting for supervisor approval and supervisor-approved
     * requests waiting for OM approval, and Admin sees all new requests.
     */
    public LeaveNotificationResponseDto notifications() {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        WorkspaceRole role = access.role();
        if (role != WorkspaceRole.ADMIN
                && role != WorkspaceRole.OPERATIONS_MANAGER
                && role != WorkspaceRole.SUPERVISOR) {
            return new LeaveNotificationResponseDto(0, List.of());
        }

        WorkspaceScopeFilter.deactivateCurrent();
        List<LeaveRecord> relevant = repository.findAll().stream()
                .filter(record -> {
                    int status = parseStatus(record.getStatusCode());
                    return switch (role) {
                        case ADMIN -> status == 0;
                        case OPERATIONS_MANAGER -> isFieldOfficerRole(record.getRoleName())
                                && (status == 0 || status == 1);
                        case SUPERVISOR -> status == 0 && access.canView(record.getUserId());
                        default -> false;
                    };
                })
                .sorted(Comparator
                        .comparing(this::notificationTimeOrFallback, Comparator.reverseOrder())
                        .thenComparing(record -> String.valueOf(record.getId()),
                                Comparator.reverseOrder()))
                .toList();

        List<LeaveNotificationDto> items = relevant.stream()
                .limit(20)
                .map(this::toNotification)
                .toList();
        return new LeaveNotificationResponseDto(relevant.size(), items);
    }

    private Instant notificationTimeOrFallback(LeaveRecord record) {
        Instant created = NotificationTime.parse(record.getCreatedDate());
        if (created != null) {
            return created;
        }
        LocalDate fromDate = parseLegacyDate(record.getFromDate());
        return fromDate != null
                ? fromDate.atStartOfDay(NotificationTime.DISPLAY_ZONE).toInstant()
                : Instant.EPOCH;
    }

    private LeaveNotificationDto toNotification(LeaveRecord leave) {
        int status = parseStatus(leave.getStatusCode());
        String label = status == 1
                ? "Leave OM approval required"
                : "Leave approval required";
        Instant created = NotificationTime.parse(leave.getCreatedDate());
        // Show and sort by when the request was raised, not the future leave
        // start date. Fall back to the leave start date for legacy rows.
        LocalDate displayDate = created != null
                ? NotificationTime.date(created)
                : parseLegacyDate(leave.getFromDate());
        String sortAt = created != null
                ? NotificationTime.format(created)
                : (displayDate != null
                        ? NotificationTime.format(displayDate.atStartOfDay(NotificationTime.DISPLAY_ZONE).toInstant())
                        : null);
        String employeeName = blankToNull(leave.getEmployeeName());
        String userId = blankToNull(leave.getUserId());
        String id = leave.getId() == null ? "" : leave.getId();
        return new LeaveNotificationDto(
                id + "-" + status,
                blankToNull(leave.getId()),
                "leave",
                label,
                employeeName != null ? employeeName : (userId != null ? userId : "Employee"),
                userId,
                displayDate,
                sortAt,
                statusLabel(status),
                true);
    }

    private boolean isFieldOfficerRole(String roleName) {
        String normalized = blankToNull(roleName);
        if (normalized == null) {
            return false;
        }
        normalized = normalized.toLowerCase(Locale.ROOT);
        return normalized.equals("field officer")
                || normalized.contains("field officer")
                || normalized.equals("fo")
                || normalized.equals("fo cp")
                || normalized.equals("t2t")
                || normalized.contains("field of");
    }

    private LeaveStatsDto buildStats(List<LeaveDto> rows) {
        long notApproved = countStatus(rows, 0);
        long supervisorApproved = countStatus(rows, 1);
        long omApproved = countStatus(rows, 2);
        long financeApproved = countStatus(rows, 3);
        long rejected = countStatus(rows, 4);
        return new LeaveStatsDto(
                rows.size(),
                notApproved,
                supervisorApproved,
                omApproved,
                financeApproved,
                rejected);
    }

    private long countStatus(List<LeaveDto> rows, int status) {
        return rows.stream().filter(row -> row.statusCode() == status).count();
    }

    private LeaveFilterOptionsDto buildOptions(List<LeaveDto> rows) {
        TreeSet<String> units = sortedSet();
        TreeSet<String> squads = sortedSet();
        TreeSet<String> territories = sortedSet();
        TreeSet<String> fots = sortedSet();
        TreeSet<String> roles = sortedSet();
        TreeSet<String> purposes = sortedSet();

        for (LeaveDto row : rows) {
            addOption(units, row.unitName());
            addOption(squads, row.squadName());
            addOption(territories, row.territoryName());
            addOption(fots, row.fotName());
            addOption(roles, row.roleName());
            addOption(purposes, row.purpose());
        }

        return new LeaveFilterOptionsDto(
                List.copyOf(units),
                List.copyOf(squads),
                List.copyOf(territories),
                List.copyOf(fots),
                List.copyOf(roles),
                List.copyOf(purposes));
    }

    private LeaveDto toDto(LeaveRecord leave) {
        LocalDate fromDate = parseLegacyDate(leave.getFromDate());
        LocalDate toDate = parseLegacyDate(leave.getToDate());
        int statusCode = parseStatus(leave.getStatusCode());
        return new LeaveDto(
                blankToNull(leave.getId()),
                blankToNull(leave.getUserId()),
                blankToNull(leave.getEmployeeName()),
                blankToNull(leave.getRoleName()),
                blankToNull(leave.getUnitName()),
                blankToNull(leave.getSquadName()),
                blankToNull(leave.getTerritoryName()),
                blankToNull(leave.getFotName()),
                fromDate,
                toDate,
                leaveDays(fromDate, toDate),
                blankToNull(leave.getPurpose()),
                blankToNull(leave.getApprovedById()),
                blankToNull(leave.getApprovedByName()),
                parseIsoDate(leave.getApprovedDate()),
                statusCode,
                statusLabel(statusCode),
                blankToNull(leave.getRemarks()),
                blankToNull(leave.getApprovalRemarks()));
    }

    private LocalDate parseLegacyDate(String value) {
        String normalized = blankToNull(value);
        if (normalized == null) {
            return null;
        }
        try {
            return LocalDate.parse(normalized, LEGACY_DATE);
        } catch (DateTimeParseException ex) {
            return parseIsoDate(normalized);
        }
    }

    private LocalDate parseIsoDate(String value) {
        String normalized = blankToNull(value);
        if (normalized == null) {
            return null;
        }
        String datePart = normalized.length() >= 10
                ? normalized.substring(0, 10)
                : normalized;
        if (datePart.startsWith("0001-")) {
            return null;
        }
        try {
            return LocalDate.parse(datePart);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private int parseStatus(String value) {
        String normalized = blankToNull(value);
        if (normalized == null) {
            return -1;
        }
        try {
            return Integer.parseInt(normalized);
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private String statusLabel(int statusCode) {
        String label = STATUS_LABELS.get(statusCode);
        if (label != null) {
            return label;
        }
        return statusCode < 0 ? "Unknown" : "Status " + statusCode;
    }

    private int leaveDays(LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null || toDate == null || toDate.isBefore(fromDate)) {
            return 0;
        }
        long days = ChronoUnit.DAYS.between(fromDate, toDate) + 1;
        return days > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) days;
    }

    private boolean overlaps(LeaveDto leave, LocalDate startDate, LocalDate endDate) {
        if (startDate != null
                && (leave.toDate() == null || leave.toDate().isBefore(startDate))) {
            return false;
        }
        return endDate == null
                || (leave.fromDate() != null && !leave.fromDate().isAfter(endDate));
    }

    private boolean matches(String value, String filter) {
        if (filter == null) {
            return true;
        }
        String normalized = blankToNull(value);
        return normalized != null && normalized.equalsIgnoreCase(filter);
    }

    private boolean contains(String value, String filter) {
        if (filter == null) {
            return true;
        }
        String normalized = blankToNull(value);
        return normalized != null
                && normalized.toLowerCase(Locale.ROOT)
                        .contains(filter.toLowerCase(Locale.ROOT));
    }

    private boolean containsAny(String filter, String... values) {
        if (filter == null) {
            return true;
        }
        for (String value : values) {
            if (contains(value, filter)) {
                return true;
            }
        }
        return false;
    }

    private TreeSet<String> sortedSet() {
        return new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    }

    private void addOption(TreeSet<String> options, String value) {
        String normalized = blankToNull(value);
        if (normalized != null) {
            options.add(normalized);
        }
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
