package com.organization.sso.applications.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateRedirectUrisRequest(
        @NotEmpty List<@NotBlank @Size(max = 2048) String> redirectUris,
        List<@NotBlank @Size(max = 2048) String> postLogoutRedirectUris) {
}
