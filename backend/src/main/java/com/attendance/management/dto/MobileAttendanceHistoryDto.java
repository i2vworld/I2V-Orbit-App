package com.attendance.management.dto;

import java.util.List;

/** The authenticated employee's own attendance history. */
public record MobileAttendanceHistoryDto(
        String username,
        String timeZone,
        int count,
        List<MobileAttendanceDto> records
) {
}
