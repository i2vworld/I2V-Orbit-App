package com.attendance.management.dto;

import java.time.LocalDate;

/**
 * The authenticated employee's attendance state for the mobile dashboard.
 *
 * <p>state is one of not_started, on_duty or completed. The timestamps are
 * stored as local Asia/Kolkata ISO text in the legacy table; the *_label fields
 * use the same 12-hour display convention as the existing Admin attendance
 * views.</p>
 */
public record MobileAttendanceDto(
        String username,
        String employeeName,
        LocalDate date,
        boolean today,
        String state,
        String rawStatus,
        String statusLabel,
        String startedAt,
        String endedAt,
        String startedAtLabel,
        String endedAtLabel,
        String duration,
        String attendanceId,
        String timeZone,
        String unitName,
        String squadName,
        String territoryName,
        String fotName
) {
}
