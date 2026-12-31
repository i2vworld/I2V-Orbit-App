package com.attendance.management.dto;

import java.util.List;

/** DTOs for Admin -> Role features and per-user feature permissions. */
public final class AdminRoleFeatureDtos {

    private AdminRoleFeatureDtos() {
    }

    public record RoleOption(
            String roleId,
            String roleName,
            long userCount
    ) {
    }

    public record FeatureOption(
            String featureId,
            String moduleId,
            String moduleName,
            String featureName,
            String aliasFeatureId,
            boolean active
    ) {
    }

    public record FeatureModule(
            String moduleId,
            String moduleName,
            List<FeatureOption> features
    ) {
    }

    public record Catalog(
            List<RoleOption> roles,
            List<FeatureModule> modules
    ) {
    }

    public record RoleState(
            String roleId,
            String roleName,
            List<String> activeFeatureIds
    ) {
    }

    public record SaveRequest(
            List<String> activeFeatureIds
    ) {
    }
}
