package com.attendance.management.dto;

import java.util.List;

/** Active module/feature catalog for the current mobile user. */
public record MobileFeatureCatalogDto(
        String username,
        String roleId,
        String roleName,
        String tenantId,
        String tenantName,
        boolean roleActive,
        int grantedCount,
        int activeFeatures,
        List<RbacModuleDto> modules
) {
}
