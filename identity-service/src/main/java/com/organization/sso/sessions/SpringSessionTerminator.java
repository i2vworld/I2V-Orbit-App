package com.organization.sso.sessions;

import com.organization.sso.security.SsoUserPrincipal;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class SpringSessionTerminator {

    private final SessionRegistry sessionRegistry;

    public SpringSessionTerminator(SessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
    }

    public void expire(String springSessionId) {
        if (springSessionId == null) {
            return;
        }
        SessionInformation information = sessionRegistry.getSessionInformation(springSessionId);
        if (information != null) {
            information.expireNow();
            sessionRegistry.removeSessionInformation(springSessionId);
        }
    }

    public void expireAllForUser(UUID userId) {
        for (Object principal : sessionRegistry.getAllPrincipals()) {
            if (principal instanceof SsoUserPrincipal ssoPrincipal
                    && ssoPrincipal.getUserId().equals(userId)) {
                for (SessionInformation information : sessionRegistry.getAllSessions(principal, false)) {
                    information.expireNow();
                    sessionRegistry.removeSessionInformation(information.getSessionId());
                }
            }
        }
    }
}
