package com.organization.sso.users.dto;

import com.organization.sso.users.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record UserStatusRequest(@NotNull AccountStatus status) {
}
