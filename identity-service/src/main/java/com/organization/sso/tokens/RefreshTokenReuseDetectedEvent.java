package com.organization.sso.tokens;

import java.util.UUID;

public record RefreshTokenReuseDetectedEvent(
        UUID userId,
        UUID sessionId,
        UUID tokenFamilyId,
        String clientId) {
}
