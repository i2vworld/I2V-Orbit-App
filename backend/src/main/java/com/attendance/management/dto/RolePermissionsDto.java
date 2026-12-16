package com.attendance.management.dto;

import java.util.List;

/** Role permission matrix for the Admin Role Features screen. */
public record RolePermissionsDto(
        String roleId,
        String roleName,
        String tenantId,
        String tenantName,
        boolean active,
        int grantedCount,
        int totalFeatures,
        int activeFeatures,
        List<RbacModuleDto> modules
) {
}
