package com.attendance.management.dto;

/** Form payload for creating/updating a user (Admin → User management). */
public record AdminUserInput(
        String userName,
        String firstName,
        String lastName,
        String mobile,
        String role,
        String version,
        String doj,
        String resignDate,
        String greytHR,
        String password,
        boolean active,
        String unitName,
        String squadName,
        String territoryName,
        String fotName
) {
}
