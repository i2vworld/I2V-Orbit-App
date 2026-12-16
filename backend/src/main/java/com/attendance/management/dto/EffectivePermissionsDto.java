package com.attendance.management.dto;

import java.util.List;

/** Effective feature permissions for one authenticated mobile user. */
public record EffectivePermissionsDto(
        String id,
        String username,
        String displayName,
        String roleId,
        String roleName,
        String tenantId,
        String tenantName,
        boolean active,
        boolean superUser,
        int grantedCount,
        int activeFeatures,
        List<RbacFeatureDto> permissions
) {
}
