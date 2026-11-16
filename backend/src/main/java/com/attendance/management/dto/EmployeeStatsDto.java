package com.attendance.management.dto;

/**
 * Per-employee aggregate for the selected period, used by the HR and Admin
 * attendance views.
 *
 * presentDays, fullDays and nightHalts count distinct attendance dates.
 * travelledKms sums the stored ApprovedKilometers text field (the plain
 * Kilometers field is 0 for almost every row of this export).
 */
public record EmployeeStatsDto(
        String userId,
        String employeeName,
        String unitName,
        String squadName,
        String territoryName,
        String fotName,
        String countryName,
        long presentDays,
        long fullDays,
        long nightHalts,
        double travelledKms
) {
}
