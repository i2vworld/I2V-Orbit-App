package com.attendance.management.dto;

/** Minimal user-to-role mapping for enriching attendance rows in the UI. */
public record UserRoleDto(String userId, String roleName) {
}
