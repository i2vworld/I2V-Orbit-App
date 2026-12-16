package com.attendance.management.dto;

/** Safe authenticated-user profile for the GroundOps mobile application. */
public record UserProfileDto(
        String id,
        String username,
        String displayName,
        String role,
        String roleId,
        String tenantId,
        String tenantName,
        boolean active,
        boolean superUser
) {

    public UserProfileDto(String id, String username, String displayName, String role) {
        this(id, username, displayName, role, null, null, null, true, false);
    }
}
