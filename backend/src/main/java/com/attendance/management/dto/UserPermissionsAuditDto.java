package com.attendance.management.dto;

import java.util.List;

/** Admin audit view of a user's role grants, overrides and effective features. */
public record UserPermissionsAuditDto(
        String id,
        String username,
        String displayName,
        String roleId,
        String roleName,
        String tenantId,
        String tenantName,
        boolean userActive,
        boolean roleActive,
        boolean superUser,
        int roleGrantedCount,
        int effectiveCount,
        List<RbacFeatureDto> roleGrants,
        List<RbacUserOverrideDto> overrides,
        List<RbacFeatureDto> effectivePermissions
) {
}
