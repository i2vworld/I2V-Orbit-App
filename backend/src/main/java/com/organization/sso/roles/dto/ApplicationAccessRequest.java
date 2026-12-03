package com.organization.sso.roles.dto;

import com.organization.sso.roles.GrantStatus;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ApplicationAccessRequest(@NotNull UUID applicationId, @NotNull GrantStatus status) {
}
