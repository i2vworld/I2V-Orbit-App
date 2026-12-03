package com.organization.sso.applications.dto;

import com.organization.sso.applications.AccessMode;
import com.organization.sso.applications.ApplicationType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateApplicationRequest(
        @NotBlank @Size(max = 200) String applicationName,

        @NotBlank @Size(max = 100)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$",
                message = "Application code may contain letters, numbers, underscore and hyphen.")
        String applicationCode,

        @NotNull ApplicationType applicationType,

        AccessMode accessMode,

        @Size(max = 1000) String description,

        @NotEmpty List<@NotBlank @Size(max = 2048) String> redirectUris,

        List<@NotBlank @Size(max = 2048) String> postLogoutRedirectUris,

        List<@NotBlank @Size(max = 100) String> scopes,

        List<@NotBlank @Size(max = 100) String> grantTypes,

        @Min(60) @Max(86400) Integer accessTokenTtlSeconds,

        @Min(300) @Max(2592000) Integer refreshTokenTtlSeconds,

        @Min(60) @Max(86400) Integer idTokenTtlSeconds,

        Boolean requireConsent,

        @Size(max = 2048) String backchannelLogoutUri,

        @Pattern(regexp = "^[A-Za-z0-9._-]*$",
                message = "Client ID may contain letters, numbers, dot, underscore and hyphen.")
        @Size(max = 100) String clientId,

        @Size(max = 200) String clientSecret) {
}
