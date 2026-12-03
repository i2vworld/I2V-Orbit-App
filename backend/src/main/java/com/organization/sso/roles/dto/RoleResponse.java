package com.organization.sso.roles.dto;

import com.organization.sso.roles.RoleType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record RoleResponse(
        UUID id,
        String roleCode,
        String roleName,
        String description,
        RoleType roleType,
        UUID applicationId,
        boolean systemRole,
        List<String> permissionCodes,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
