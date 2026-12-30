package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

/** Full payload for the HR monthly attendance workbook. */
public record HrAttendanceSheetDto(
        LocalDate startDate,
        LocalDate endDate,
        int periodDays,
        int sundays,
        List<HrSheetDayDto> days,
        List<HrSheetEmployeeDto> employees
) {
}
