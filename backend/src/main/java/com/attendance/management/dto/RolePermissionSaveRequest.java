package com.attendance.management.dto;

import java.util.List;

/**
 * Save the role's grants. Feature IDs are the business FeatureId values from
 * dbo.Feature. When moduleId is supplied only that module is replaced; when it
 * is null the whole role is replaced. An empty list revokes in that scope.
 */
public record RolePermissionSaveRequest(
        List<String> featureIds,
        String moduleId
) {
}
