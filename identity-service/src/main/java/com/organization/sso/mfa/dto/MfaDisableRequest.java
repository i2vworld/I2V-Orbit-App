package com.organization.sso.mfa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MfaDisableRequest(
        @NotBlank @Size(max = 20) String code,
        @NotBlank @Size(max = 128) String password) {
}
