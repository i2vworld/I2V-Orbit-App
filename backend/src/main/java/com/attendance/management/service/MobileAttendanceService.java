package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileAttendanceCalendarDto;
import com.attendance.management.dto.MobileAttendanceDto;
import com.attendance.management.dto.MobileAttendanceHistoryDto;
import com.attendance.management.dto.MobileAttendancePunchRequest;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.AttendanceConflictException;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.exception.InvalidFilterException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Mobile attendance operations for the authenticated employee.
 *
 * <p>The legacy dbo.Attendence table is a flattened nvarchar export without a
 * primary key. The service therefore uses guarded, transactional JDBC writes,
 * never accepts an employee id from the request, and serializes check-in/out
 * operations per employee with a SQL Server application lock. It preserves the
 * existing exported column names and the existing Admin read model.</p>
 */
@Service
public class MobileAttendanceService {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final ZoneOffset UTC = ZoneOffset.UTC;
    private static final DateTimeFormatter PUNCH_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSS");
    private static final DateTimeFormatter DISPLAY_FORMAT =
            DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter OFFSET_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");
    private static final DateTimeFormatter CREATED_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");
    private static final int MAX_HISTORY = 100;
    private static final long FULL_DAY_MINUTES = 6 * 60;

    private static final String ROW_SELECT = """
            SELECT TOP 100 _id, [Date], AttendenceStatus, PunchInTime, PunchOutTime,
                   Duration, UserName, UserFirstName,
                   L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name
            FROM dbo.Attendence
            WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
            """;

    private static final String OPEN_ROW_WHERE = """
            AND PunchInTime IS NOT NULL
            AND LTRIM(RTRIM(PunchInTime)) <> ''
            AND (PunchOutTime IS NULL
                 OR LTRIM(RTRIM(PunchOutTime)) = ''
                 OR PunchOutTime LIKE '0001-01-01%')
            """;

    private final JdbcTemplate jdbc;
    private final RbacService rbacService;
    private final String attendanceFeatureId;

    public MobileAttendanceService(
            JdbcTemplate jdbc,
            RbacService rbacService,
            @Value("${app.attendance.mobile-feature-id:FT0027}") String attendanceFeatureId) {
        this.jdbc = jdbc;
        this.rbacService = rbacService;
        this.attendanceFeatureId = attendanceFeatureId;
    }

    @Transactional(readOnly = true)
    public MobileAttendanceDto today(String username) {
        Actor actor = resolveActor(username);
        LocalDate today = LocalDate.now(INDIA);
        List<AttendanceRow> todayRows = loadTodayRows(actor.username(), today);
        AttendanceRow row = latestRecorded(todayRows);
        if (row == null) {
            row = latestActiveOpen(actor.username(), today);
        }
        return toDto(row, actor, today);
    }

    @Transactional
    public MobileAttendanceDto checkIn(String username, MobileAttendancePunchRequest request) {
        Actor actor = resolveActor(username);
        acquireEmployeeLock(actor.username());
        LocalDate today = LocalDate.now(INDIA);

        if (latestActiveOpen(actor.username(), today) != null) {
            throw new AttendanceConflictException("An active check-in already exists.");
        }

        List<AttendanceRow> todayRows = loadTodayRows(actor.username(), today);
        for (AttendanceRow row : todayRows) {
            if (hasRecordedState(row)) {
                throw new AttendanceConflictException(
                        "Today's attendance is already recorded.");
            }
        }

        LocalDateTime now = LocalDateTime.now(INDIA);
        String nowPunch = now.format(PUNCH_FORMAT);
        String createdDate = startOfDayUtc(today);
        AttendanceRow draft = todayRows.isEmpty() ? null : todayRows.get(0);
        AttendanceRow saved;

        if (draft != null) {
            jdbc.update("""
                    UPDATE dbo.Attendence
                    SET [Date] = ?, Day = ?, Month = ?, Year = ?, FinYear = ?,
                        AttendenceStatus = 'StartedWork',
                        PunchInTime = ?, PunchInLatitude = ?, PunchInLongitude = ?,
                        Duration = '00:00', Source = 'Mobile', Status = '0',
                        Regularization = '0', UserName = ?, UserFirstName = ?,
                        L1Id = ?, L1Name = ?, L2Id = ?, L2Name = ?,
                        L3Id = ?, L3Name = ?, L4Id = ?, L4Name = ?,
                        L5Id = ?, L5Name = ?, TenantId = ?, TenantName = ?,
                        CreatedBy = ?, CreatedDate = ?, UpdatedBy = '', UpdatedDate = ''
                    WHERE _id = ?
                    """,
                    today.toString(),
                    Integer.toString(today.getDayOfMonth()),
                    Integer.toString(today.getMonthValue()),
                    Integer.toString(today.getYear()),
                    financialYear(today),
                    nowPunch,
                    textOrEmpty(request == null ? null : request.latitude()),
                    textOrEmpty(request == null ? null : request.longitude()),
                    actor.username(),
                    actor.employeeName(),
                    actor.l1Id(), actor.l1Name(), actor.l2Id(), actor.l2Name(),
                    actor.l3Id(), actor.l3Name(), actor.l4Id(), actor.l4Name(),
                    actor.l5Id(), actor.l5Name(),
                    actor.tenantId(), actor.tenantName(),
                    actor.username(), createdDate,
                    draft.id());
            saved = loadRowById(draft.id());
        } else {
            String id = newRowId();
            jdbc.update("""
                    INSERT INTO dbo.Attendence
                    (_id, AppId, AttendenceLocalId, [Date], Day, Month, Year, FinYear,
                     AttendenceStatus, PunchInTime, PunchInLatitude, PunchInLongitude,
                     Duration, Kilometers, ApprovedKilometers, NightHalt, NightHaltAmount,
                     UserName, UserFirstName,
                     L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name,
                     TenantId, TenantName, Source, Status, Regularization,
                     CreatedBy, CreatedDate, UpdatedBy, UpdatedDate, lat, lon)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'StartedWork', ?, ?, ?,
                            '00:00', '0.0', '0.0', '0', '0.0',
                            ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                            'Mobile', '0', '0', ?, ?, '', '', ?, ?)
                    """,
                    id,
                    UUID.randomUUID().toString(),
                    UUID.randomUUID().toString(),
                    today.toString(),
                    Integer.toString(today.getDayOfMonth()),
                    Integer.toString(today.getMonthValue()),
                    Integer.toString(today.getYear()),
                    financialYear(today),
                    nowPunch,
                    textOrEmpty(request == null ? null : request.latitude()),
                    textOrEmpty(request == null ? null : request.longitude()),
                    actor.username(),
                    actor.employeeName(),
                    actor.l1Id(), actor.l1Name(), actor.l2Id(), actor.l2Name(),
                    actor.l3Id(), actor.l3Name(), actor.l4Id(), actor.l4Name(),
                    actor.l5Id(), actor.l5Name(),
                    actor.tenantId(), actor.tenantName(),
                    actor.username(), createdDate,
                    textOrEmpty(request == null ? null : request.latitude()),
                    textOrEmpty(request == null ? null : request.longitude()));
            saved = loadRowById(id);
        }

        if (saved == null) {
            throw new IllegalStateException("The attendance record could not be reloaded.");
        }
        return toDto(saved, actor, today);
    }

    @Transactional
    public MobileAttendanceDto checkOut(String username, MobileAttendancePunchRequest request) {
        Actor actor = resolveActor(username);
        acquireEmployeeLock(actor.username());
        AttendanceRow open = latestActiveOpen(actor.username(), LocalDate.now(INDIA));
        if (open == null) {
            throw new AttendanceConflictException("No active check-in was found.");
        }

        LocalDateTime start = parseLocal(open.punchInTime());
        LocalDateTime end = LocalDateTime.now(INDIA);
        long minutes = start == null ? 0 : Math.max(0, ChronoUnit.MINUTES.between(start, end));
        String duration = formatDuration(minutes);
        String status = minutes >= FULL_DAY_MINUTES ? "FullDay" : "HalfDay";
        String updatedDate = OffsetDateTime.now(UTC).format(OFFSET_FORMAT);

        jdbc.update("""
                UPDATE dbo.Attendence
                SET PunchOutTime = ?, PunchOutLatitude = ?, PunchOutLongitude = ?,
                    Duration = ?, AttendenceStatus = ?,
                    UpdatedBy = ?, UpdatedDate = ?, lat = ?, lon = ?
                WHERE _id = ?
                """,
                end.format(PUNCH_FORMAT),
                textOrEmpty(request == null ? null : request.latitude()),
                textOrEmpty(request == null ? null : request.longitude()),
                duration,
                status,
                actor.username(),
                updatedDate,
                textOrEmpty(request == null ? null : request.latitude()),
                textOrEmpty(request == null ? null : request.longitude()),
                open.id());

        AttendanceRow saved = loadRowById(open.id());
        if (saved == null) {
            throw new IllegalStateException("The attendance record could not be reloaded.");
        }
        return toDto(saved, actor, LocalDate.now(INDIA));
    }

    @Transactional(readOnly = true)
    public MobileAttendanceHistoryDto history(String username, int limit) {
        Actor actor = resolveActor(username);
        int safeLimit = Math.min(Math.max(limit, 1), MAX_HISTORY);
        List<AttendanceRow> rows = jdbc.query(
                ROW_SELECT + " ORDER BY [Date] DESC, PunchInTime DESC, _id DESC",
                (rs, rowNum) -> mapRow(rs),
                actor.username());
        List<MobileAttendanceDto> records = new ArrayList<>();
        LocalDate today = LocalDate.now(INDIA);
        for (AttendanceRow row : rows) {
            if (records.size() >= safeLimit) {
                break;
            }
            records.add(toDto(row, actor, today));
        }
        return new MobileAttendanceHistoryDto(
                actor.username(), INDIA.getId(), records.size(), records);
    }

    @Transactional(readOnly = true)
    public MobileAttendanceCalendarDto calendar(String username, String month) {
        Actor actor = resolveActor(username);
        YearMonth target = parseMonth(month);
        LocalDate start = target.atDay(1);
        LocalDate end = target.atEndOfMonth();
        List<AttendanceRow> rows = jdbc.query(
                ROW_SELECT
                        + " AND [Date] >= ? AND [Date] <= ?"
                        + " ORDER BY [Date] DESC, PunchInTime DESC, _id DESC",
                (rs, rowNum) -> mapRow(rs),
                actor.username(),
                start.toString(),
                end.toString());
        Map<LocalDate, AttendanceRow> latestByDate = new LinkedHashMap<>();
        for (AttendanceRow row : rows) {
            LocalDate date = parseDate(row.attendanceDate());
            if (date != null) {
                latestByDate.putIfAbsent(date, row);
            }
        }
        LocalDate today = LocalDate.now(INDIA);
        List<MobileAttendanceDto> records = latestByDate.values().stream()
                .map(row -> toDto(row, actor, today))
                .toList();
        return new MobileAttendanceCalendarDto(
                actor.username(), target.toString(), INDIA.getId(), records.size(), records);
    }

    /* ------------------------------------------------------------------ */
    /* Actor / permission                                                  */
    /* ------------------------------------------------------------------ */

    private Actor resolveActor(String username) {
        String normalized = username == null ? "" : username.trim();
        if (normalized.isEmpty()) {
            throw new InvalidCredentialsException();
        }
        EffectivePermissionsDto permissions = rbacService.effectivePermissions(normalized);
        boolean allowed = permissions.permissions() != null
                && permissions.permissions().stream()
                        .filter(feature -> feature.granted())
                        .map(RbacFeatureDto::featureId)
                        .anyMatch(featureId -> attendanceFeatureId.equalsIgnoreCase(featureId));
        if (!allowed) {
            throw new ForbiddenException(
                    "The attendance feature is not enabled for this account.");
        }

        UserRow user = loadUserRow(permissions.username());
        if (user == null) {
            throw new InvalidCredentialsException();
        }
        String displayName = textOrNull(permissions.displayName());
        if (displayName == null) {
            displayName = displayName(user.firstName(), user.lastName(), user.username());
        }
        return new Actor(
                user.username(),
                displayName,
                permissions.tenantId(),
                permissions.tenantName(),
                user.l1Id(), user.l1Name(), user.l2Id(), user.l2Name(),
                user.l3Id(), user.l3Name(), user.l4Id(), user.l4Name(),
                user.l5Id(), user.l5Name());
    }

    private UserRow loadUserRow(String username) {
        List<UserRow> rows = jdbc.query("""
                SELECT _id, UserName, FirstName, LastName,
                       L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name,
                       L5Id, L5Name, TenantId, TenantName
                FROM dbo.UserDetails
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                """, (rs, rowNum) -> new UserRow(
                rs.getString("_id"),
                rs.getString("UserName"),
                rs.getString("FirstName"),
                rs.getString("LastName"),
                rs.getString("L1Id"), rs.getString("L1Name"),
                rs.getString("L2Id"), rs.getString("L2Name"),
                rs.getString("L3Id"), rs.getString("L3Name"),
                rs.getString("L4Id"), rs.getString("L4Name"),
                rs.getString("L5Id"), rs.getString("L5Name"),
                rs.getString("TenantId"), rs.getString("TenantName")), username);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /* ------------------------------------------------------------------ */
    /* Attendance reads                                                    */
    /* ------------------------------------------------------------------ */

    private List<AttendanceRow> loadTodayRows(String username, LocalDate date) {
        return jdbc.query(
                ROW_SELECT
                        + " AND [Date] = ?"
                        + " ORDER BY PunchInTime DESC, _id DESC",
                (rs, rowNum) -> mapRow(rs),
                username,
                date.toString());
    }

    private AttendanceRow latestActiveOpen(String username, LocalDate today) {
        List<AttendanceRow> rows = jdbc.query(
                ROW_SELECT + OPEN_ROW_WHERE
                        + " AND [Date] >= ?"
                        + " ORDER BY [Date] DESC, PunchInTime DESC, _id DESC",
                (rs, rowNum) -> mapRow(rs),
                username,
                today.minusDays(1).toString());
        return rows.isEmpty() ? null : rows.get(0);
    }

    private AttendanceRow loadRowById(String id) {
        List<AttendanceRow> rows = jdbc.query("""
                SELECT TOP 1 _id, [Date], AttendenceStatus, PunchInTime, PunchOutTime,
                       Duration, UserName, UserFirstName,
                       L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name
                FROM dbo.Attendence WHERE _id = ?
                """, (rs, rowNum) -> mapRow(rs), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private AttendanceRow latestRecorded(List<AttendanceRow> rows) {
        return rows.stream().filter(this::hasRecordedState).findFirst().orElse(null);
    }

    private boolean hasRecordedState(AttendanceRow row) {
        return textOrNull(row.punchInTime()) != null
                || textOrNull(row.punchOutTime()) != null
                || textOrNull(row.status()) != null;
    }

    private boolean isOpen(AttendanceRow row) {
        String punchOut = textOrNull(row.punchOutTime());
        return textOrNull(row.punchInTime()) != null
                && (punchOut == null || punchOut.startsWith("0001-01-01"));
    }

    private AttendanceRow mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new AttendanceRow(
                rs.getString("_id"),
                rs.getString("Date"),
                rs.getString("AttendenceStatus"),
                rs.getString("PunchInTime"),
                rs.getString("PunchOutTime"),
                rs.getString("Duration"),
                rs.getString("UserName"),
                rs.getString("UserFirstName"),
                rs.getString("L2Id"), rs.getString("L2Name"),
                rs.getString("L3Id"), rs.getString("L3Name"),
                rs.getString("L4Id"), rs.getString("L4Name"),
                rs.getString("L5Id"), rs.getString("L5Name"));
    }

    private MobileAttendanceDto toDto(AttendanceRow row, Actor actor, LocalDate today) {
        if (row == null) {
            return new MobileAttendanceDto(
                    actor.username(), actor.employeeName(), today, true,
                    "not_started", null, "Not started",
                    null, null, null, null, "00:00", null,
                    INDIA.getId(), actor.l2Name(), actor.l3Name(), actor.l4Name(), actor.l5Name());
        }
        LocalDate date = parseDate(row.attendanceDate());
        boolean open = isOpen(row);
        boolean completed = !open && hasRecordedState(row);
        String state = open ? "on_duty" : completed ? "completed" : "not_started";
        String rawStatus = textOrNull(row.status());
        String statusLabel = switch (state) {
            case "on_duty" -> "On duty";
            case "completed" -> rawStatus == null ? "Completed" : rawStatus;
            default -> "Not started";
        };
        return new MobileAttendanceDto(
                actor.username(),
                textOrNull(row.employeeName()) == null ? actor.employeeName() : row.employeeName(),
                date == null ? today : date,
                date == null || date.equals(today),
                state,
                rawStatus,
                statusLabel,
                textOrNull(row.punchInTime()),
                textOrNull(row.punchOutTime()),
                formatDisplay(row.punchInTime()),
                formatDisplay(row.punchOutTime()),
                textOrNull(row.duration()) == null ? "00:00" : row.duration(),
                row.id(),
                INDIA.getId(),
                row.l2Name() == null ? actor.l2Name() : row.l2Name(),
                row.l3Name() == null ? actor.l3Name() : row.l3Name(),
                row.l4Name() == null ? actor.l4Name() : row.l4Name(),
                row.l5Name() == null ? actor.l5Name() : row.l5Name());
    }

    /* ------------------------------------------------------------------ */
    /* Writes / lock                                                       */
    /* ------------------------------------------------------------------ */

    private void acquireEmployeeLock(String username) {
        String resource = "groundops.attendance:" + username.toLowerCase(Locale.ROOT);
        Integer result = jdbc.queryForObject("""
                DECLARE @result int;
                EXEC @result = sp_getapplock
                    @Resource = ?,
                    @LockMode = 'Exclusive',
                    @LockOwner = 'Transaction',
                    @LockTimeout = 10000;
                SELECT @result;
                """, Integer.class, resource);
        if (result == null || result < 0) {
            throw new AttendanceConflictException(
                    "Another attendance action is in progress. Try again.");
        }
    }

    private static String startOfDayUtc(LocalDate date) {
        return date.atStartOfDay(INDIA)
                .toOffsetDateTime()
                .withOffsetSameInstant(UTC)
                .format(CREATED_FORMAT);
    }

    private static String financialYear(LocalDate date) {
        int startYear = date.getMonthValue() >= 4 ? date.getYear() : date.getYear() - 1;
        return startYear + "-" + String.format("%02d", (startYear + 1) % 100);
    }

    private static String formatDuration(long minutes) {
        long safe = Math.max(0, minutes);
        return String.format("%02d:%02d", safe / 60, safe % 60);
    }

    private static String newRowId() {
        return String.valueOf(System.currentTimeMillis())
                + String.format("%05d", ThreadLocalRandom.current().nextInt(0, 100000));
    }

    /* ------------------------------------------------------------------ */
    /* Parsing / formatting                                                */
    /* ------------------------------------------------------------------ */

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static LocalDateTime parseLocal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().replace(' ', 'T')
                .replaceFirst("([+-]\\d{2})(\\d{2})$", "$1:$2");
        try {
            return LocalDateTime.parse(normalized);
        } catch (DateTimeParseException ignored) {
            // Continue with offset-aware formats.
        }
        try {
            return OffsetDateTime.parse(normalized)
                    .atZoneSameInstant(INDIA)
                    .toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            // Continue with a date-only value.
        }
        return null;
    }

    private static String formatDisplay(String value) {
        LocalDateTime local = parseLocal(value);
        return local == null ? null : local.format(DISPLAY_FORMAT);
    }

    private static YearMonth parseMonth(String value) {
        if (value == null || value.isBlank()) {
            return YearMonth.now(INDIA);
        }
        try {
            return YearMonth.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new InvalidFilterException("month must use yyyy-MM.");
        }
    }

    private static String textOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static String textOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String displayName(String first, String last, String username) {
        String value = ((textOrNull(first) == null ? "" : first.trim()) + " "
                + (textOrNull(last) == null ? "" : last.trim())).trim();
        return value.isEmpty() ? username : value;
    }

    /* ------------------------------------------------------------------ */
    /* Internal rows                                                       */
    /* ------------------------------------------------------------------ */

    private record Actor(
            String username,
            String employeeName,
            String tenantId,
            String tenantName,
            String l1Id,
            String l1Name,
            String l2Id,
            String l2Name,
            String l3Id,
            String l3Name,
            String l4Id,
            String l4Name,
            String l5Id,
            String l5Name) {
    }

    private record UserRow(
            String id,
            String username,
            String firstName,
            String lastName,
            String l1Id,
            String l1Name,
            String l2Id,
            String l2Name,
            String l3Id,
            String l3Name,
            String l4Id,
            String l4Name,
            String l5Id,
            String l5Name,
            String tenantId,
            String tenantName) {
    }

    private record AttendanceRow(
            String id,
            String attendanceDate,
            String status,
            String punchInTime,
            String punchOutTime,
            String duration,
            String username,
            String employeeName,
            String l2Id,
            String l2Name,
            String l3Id,
            String l3Name,
            String l4Id,
            String l4Name,
            String l5Id,
            String l5Name) {
    }
}
