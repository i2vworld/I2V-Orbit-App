package com.organization.sso.security;

import com.organization.sso.sessions.SsoSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class SsoLogoutHandler implements LogoutHandler {

    private final SsoSessionService sessionService;

    public SsoLogoutHandler(SsoSessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Override
    public void logout(HttpServletRequest request, HttpServletResponse response,
                       Authentication authentication) {
        HttpSession session = request.getSession(false);
        UUID userId = null;
        String username = authentication == null ? null : authentication.getName();
        if (authentication != null
                && authentication.getPrincipal() instanceof SsoUserPrincipal principal) {
            userId = principal.getUserId();
            username = principal.getUsername();
        }
        if (session != null) {
            sessionService.revokeBySpringSessionId(session.getId(), "LOGOUT", userId, username);
        }
        sessionService.recordLogout(userId, username, request);
    }
}
