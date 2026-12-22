package com.attendance.management.dto;

/** Current signed-in employee profile fields used by the workspace shell. */
public record CurrentEmployeeDto(
        String id,
        String username,
        String displayName,
        String role,
        String avatarUrl
) {
}
