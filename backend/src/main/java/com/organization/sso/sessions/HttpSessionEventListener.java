package com.organization.sso.sessions;

import org.springframework.context.event.EventListener;
import org.springframework.security.web.session.HttpSessionDestroyedEvent;
import org.springframework.stereotype.Component;

@Component
public class HttpSessionEventListener {

    private final SsoSessionService sessionService;

    public HttpSessionEventListener(SsoSessionService sessionService) {
        this.sessionService = sessionService;
    }

    @EventListener
    public void onSessionDestroyed(HttpSessionDestroyedEvent event) {
        String springSessionId = event.getSession().getId();
        sessionService.revokeBySpringSessionId(springSessionId, "SESSION_DESTROYED", null, null);
    }
}
