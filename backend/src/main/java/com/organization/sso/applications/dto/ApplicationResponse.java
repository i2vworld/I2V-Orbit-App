package com.organization.sso.applications.dto;

import com.organization.sso.applications.AccessMode;
import com.organization.sso.applications.ApplicationStatus;
import com.organization.sso.applications.ApplicationType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record ApplicationResponse(
        UUID id,
        String applicationName,
        String applicationCode,
        ApplicationType applicationType,
        AccessMode accessMode,
        String description,
        ApplicationStatus status,
        UUID oauthClientId,
        String clientId,
        boolean requirePkce,
        boolean requireConsent,
        String backchannelLogoutUri,
        List<String> redirectUris,
        List<String> postLogoutRedirectUris,
        List<String> scopes,
        List<String> grantTypes,
        int accessTokenTtlSeconds,
        int refreshTokenTtlSeconds,
        int idTokenTtlSeconds,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
