package com.organization.sso.sessions;

import com.organization.sso.audit.AuditService;
import com.organization.sso.audit.LoginEventType;
import com.organization.sso.tokens.AuthorizationRevocationService;
import com.organization.sso.tokens.BackChannelLogoutService;
import com.organization.sso.tokens.RefreshTokenService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class SessionRevocationListener {

    private final RefreshTokenService refreshTokenService;
    private final AuthorizationRevocationService authorizationRevocationService;
    private final SpringSessionTerminator springSessionTerminator;
    private final BackChannelLogoutService backChannelLogoutService;
    private final AuditService auditService;

    public SessionRevocationListener(RefreshTokenService refreshTokenService,
                                     AuthorizationRevocationService authorizationRevocationService,
                                     SpringSessionTerminator springSessionTerminator,
                                     BackChannelLogoutService backChannelLogoutService,
                                     AuditService auditService) {
        this.refreshTokenService = refreshTokenService;
        this.authorizationRevocationService = authorizationRevocationService;
        this.springSessionTerminator = springSessionTerminator;
        this.backChannelLogoutService = backChannelLogoutService;
        this.auditService = auditService;
    }

    @EventListener
    public void onSessionRevoked(SsoSessionRevokedEvent event) {
        List<String> clientIds = refreshTokenService.clientIdsForSession(event.sessionId());
        List<String> authorizationIds = refreshTokenService.revokeForSession(event.sessionId());
        authorizationRevocationService.revokeIds(authorizationIds);
        springSessionTerminator.expire(event.springSessionId());

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("reason", event.reason());
        details.put("revokedSessions", 1);
        details.put("revokedAuthorizations", authorizationIds.size());
        auditService.success("SSO_SESSION_REVOKED", event.actorId(), event.actorUsername(),
                "SESSION", event.sessionId().toString(), null, details);

        if (!"LOGOUT".equals(event.reason()) && !"OIDC_LOGOUT".equals(event.reason())
                && !"SESSION_DESTROYED".equals(event.reason())) {
            auditService.login(LoginEventType.FORCED_LOGOUT, event.userId(), null, null, event.reason());
        }

        backChannelLogoutService.notifyClients(event.userId(), event.sessionId(), clientIds);
    }
}
