package com.attendance.management.dto;

/** One row of the Admin → User management table (dbo.UserDetails). */
public record AdminUserDto(
        String id,
        String userName,
        String firstName,
        String lastName,
        String mobile,
        String role,
        String version,
        String doj,
        String resignDate,
        String greytHR,
        boolean active,
        String unitName,
        String squadName,
        String territoryName,
        String fotName,
        String password
) {
}
