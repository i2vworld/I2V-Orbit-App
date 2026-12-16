package com.attendance.management.dto;

import java.util.List;

/** A module and its features for the Admin permission matrix or mobile catalog. */
public record RbacModuleDto(
        String id,
        String moduleId,
        String moduleName,
        boolean active,
        int grantedCount,
        int totalFeatures,
        int activeFeatures,
        List<RbacFeatureDto> features
) {
}
