package com.organization.sso.tokens;

import com.organization.sso.audit.AuditService;
import com.organization.sso.audit.LoginEventType;
import com.organization.sso.sessions.SsoSessionService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RefreshTokenReuseListener {

    private final RefreshTokenService refreshTokenService;
    private final AuthorizationRevocationService authorizationRevocationService;
    private final SsoSessionService sessionService;
    private final AuditService auditService;

    public RefreshTokenReuseListener(RefreshTokenService refreshTokenService,
                                     AuthorizationRevocationService authorizationRevocationService,
                                     SsoSessionService sessionService,
                                     AuditService auditService) {
        this.refreshTokenService = refreshTokenService;
        this.authorizationRevocationService = authorizationRevocationService;
        this.sessionService = sessionService;
        this.auditService = auditService;
    }

    @EventListener
    public void onReuseDetected(RefreshTokenReuseDetectedEvent event) {
        List<String> authorizationIds = refreshTokenService.revokeFamily(
                event.tokenFamilyId(), "REUSE_DETECTED");
        authorizationRevocationService.revokeIds(authorizationIds);
        if (event.sessionId() != null) {
            sessionService.revoke(event.sessionId(), "REFRESH_TOKEN_REUSE", null, null);
        }
        auditService.failure("REFRESH_TOKEN_REUSE_DETECTED", event.userId(), null,
                "REFRESH_TOKEN_FAMILY", event.tokenFamilyId().toString(), null,
                java.util.Map.of("clientId", event.clientId()));
        auditService.login(LoginEventType.TOKEN_REUSE_DETECTED, event.userId(), null, null,
                "REFRESH_TOKEN_REUSE");
    }
}
