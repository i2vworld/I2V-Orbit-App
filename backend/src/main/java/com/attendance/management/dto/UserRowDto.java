package com.attendance.management.dto;

import java.time.LocalDate;

/**
 * One employee in the admin user directory, derived from the attendance
 * table (the only source this project has for people data).
 *
 * The UI derives Active/Inactive from lastDate against the latest attendance
 * date, and joins the role from dbo.Leaves on the client.
 */
public record UserRowDto(
        String userId,
        String employeeName,
        String countryName,
        String unitName,
        String squadName,
        LocalDate firstDate,
        LocalDate lastDate,
        long recordCount
) {
}
