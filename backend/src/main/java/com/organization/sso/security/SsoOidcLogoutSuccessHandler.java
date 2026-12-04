package com.organization.sso.security;

import com.organization.sso.sessions.SsoSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcLogoutAuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.UUID;

@Component
public class SsoOidcLogoutSuccessHandler implements AuthenticationSuccessHandler {

    private final SsoSessionService sessionService;
    private final RegisteredClientRepository registeredClientRepository;
    private final SecurityContextLogoutHandler securityContextLogoutHandler =
            new SecurityContextLogoutHandler();

    public SsoOidcLogoutSuccessHandler(SsoSessionService sessionService,
                                       RegisteredClientRepository registeredClientRepository) {
        this.sessionService = sessionService;
        this.registeredClientRepository = registeredClientRepository;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        String redirect = "/sso/login?logout";
        String state = null;
        UUID userId = null;
        if (authentication instanceof OidcLogoutAuthenticationToken token) {
            state = token.getState();
            if (token.getSessionId() != null) {
                try {
                    UUID sid = UUID.fromString(token.getSessionId());
                    sessionService.revoke(sid, "OIDC_LOGOUT", null, null);
                } catch (IllegalArgumentException ignored) {
                    // The id_token_hint contained a non-SSO sid; the browser session is handled below.
                }
            }
            String requested = token.getPostLogoutRedirectUri();
            if (requested != null) {
                RegisteredClient client = registeredClientRepository.findByClientId(token.getClientId());
                if (client != null && client.getPostLogoutRedirectUris().contains(requested)) {
                    redirect = requested;
                }
            }
            if (token.getIdToken() != null && token.getIdToken().getSubject() != null) {
                try {
                    userId = UUID.fromString(token.getIdToken().getSubject());
                } catch (IllegalArgumentException ignored) {
                    userId = null;
                }
            }
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            sessionService.revokeBySpringSessionId(session.getId(), "OIDC_LOGOUT", userId, null);
            sessionService.recordLogout(userId, null, request);
        }
        securityContextLogoutHandler.logout(request, response, authentication);
        if (state != null && !state.isBlank()) {
            redirect = UriComponentsBuilder.fromUriString(redirect)
                    .queryParam("state", state)
                    .build(true)
                    .toUriString();
        }
        response.sendRedirect(redirect);
    }
}
