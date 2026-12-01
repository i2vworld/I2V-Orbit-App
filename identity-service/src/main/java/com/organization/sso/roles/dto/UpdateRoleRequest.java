package com.organization.sso.roles.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateRoleRequest(
        @NotBlank @Size(max = 150) String roleName,
        @Size(max = 500) String description) {
}
