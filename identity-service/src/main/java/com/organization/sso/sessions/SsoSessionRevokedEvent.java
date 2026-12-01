package com.organization.sso.sessions;

import java.util.UUID;

public record SsoSessionRevokedEvent(
        UUID sessionId,
        UUID userId,
        String springSessionId,
        String reason,
        UUID actorId,
        String actorUsername) {
}
