package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Whole-period employee statistics for the HR and Admin views. The list is
 * complete (no paging) so the browser can filter, search, paginate and export
 * without more requests.
 */
public record EmployeeStatsPageDto(
        LocalDate startDate,
        LocalDate endDate,
        int periodDays,
        int sundays,
        long nightHalts,
        long employeeCount,
        List<EmployeeStatsDto> employees
) {
}
