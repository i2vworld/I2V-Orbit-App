package com.attendance.management.dto;

/** Authorization-code exchange from the GroundOps frontend SSO callback. */
public record SsoExchangeRequest(
        String code,
        String codeVerifier,
        String redirectUri
) {
}
