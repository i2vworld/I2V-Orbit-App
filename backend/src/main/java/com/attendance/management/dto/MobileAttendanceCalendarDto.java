package com.attendance.management.dto;

import java.util.List;

/** The authenticated employee's attendance calendar for one month. */
public record MobileAttendanceCalendarDto(
        String username,
        String month,
        String timeZone,
        int count,
        List<MobileAttendanceDto> records
) {
}
