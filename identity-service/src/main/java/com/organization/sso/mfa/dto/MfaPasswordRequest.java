package com.organization.sso.mfa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MfaPasswordRequest(@NotBlank @Size(max = 128) String password) {
}
