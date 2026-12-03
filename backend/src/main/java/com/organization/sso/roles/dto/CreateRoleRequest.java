package com.organization.sso.roles.dto;

import com.organization.sso.roles.RoleType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreateRoleRequest(
        @NotBlank @Size(max = 100)
        @Pattern(regexp = "^[A-Za-z0-9_]+$",
                message = "Role code may contain letters, numbers and underscore.")
        String roleCode,

        @NotBlank @Size(max = 150) String roleName,

        @Size(max = 500) String description,

        @NotNull RoleType roleType,

        UUID applicationId,

        List<@NotBlank @Size(max = 150) String> permissionCodes) {
}
