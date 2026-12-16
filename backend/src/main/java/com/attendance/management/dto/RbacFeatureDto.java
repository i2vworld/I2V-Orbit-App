package com.attendance.management.dto;

/** One feature in a role/mobile permission response. */
public record RbacFeatureDto(
        String id,
        String featureId,
        String aliasFeatureId,
        String featureName,
        String moduleId,
        String moduleName,
        boolean active,
        boolean granted,
        boolean readOnly,
        String source
) {
}
