package com.organization.sso.applications.dto;

import com.organization.sso.applications.AccessMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateApplicationRequest(
        @Size(max = 200) String applicationName,
        AccessMode accessMode,
        @Size(max = 1000) String description,
        List<@Size(max = 100) String> scopes,
        List<@Size(max = 100) String> grantTypes,
        @Min(60) @Max(86400) Integer accessTokenTtlSeconds,
        @Min(300) @Max(2592000) Integer refreshTokenTtlSeconds,
        @Min(60) @Max(86400) Integer idTokenTtlSeconds,
        Boolean requireConsent,
        @Size(max = 2048) String backchannelLogoutUri) {
}
