package com.attendance.management.dto;

/** One calendar column in the HR monthly attendance sheet. */
public record HrSheetDayDto(
        String date,
        String weekday,
        int day,
        boolean sunday,
        String monthKey
) {
}
