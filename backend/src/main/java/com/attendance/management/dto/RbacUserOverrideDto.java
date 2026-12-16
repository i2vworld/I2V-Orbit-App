package com.attendance.management.dto;

/** One legacy user_feature_mapping row with validation context. */
public record RbacUserOverrideDto(
        String id,
        String featureId,
        String aliasFeatureId,
        String featureName,
        String moduleId,
        String moduleName,
        boolean active,
        boolean valid,
        String reason
) {
}
