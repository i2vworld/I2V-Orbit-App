package com.organization.sso.security;

import com.organization.sso.sessions.SsoSession;
import com.organization.sso.sessions.SsoSessionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

@Component
public class SsoSessionActivityFilter extends OncePerRequestFilter {

    private final SsoSessionService sessionService;

    public SsoSessionActivityFilter(SsoSessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            HttpSession httpSession = request.getSession(false);
            if (httpSession != null) {
                Object value = httpSession.getAttribute(SsoSessionService.SESSION_ATTRIBUTE);
                if (value != null) {
                    UUID sessionId = parse(value.toString());
                    if (sessionId == null) {
                        httpSession.invalidate();
                        SecurityContextHolder.clearContext();
                        response.sendRedirect("/login?expired");
                        return;
                    }
                    Optional<SsoSession> active = sessionService.touch(sessionId);
                    if (active.isEmpty()) {
                        httpSession.invalidate();
                        SecurityContextHolder.clearContext();
                        if (wantsHtml(request)) {
                            response.sendRedirect("/login?expired");
                        } else {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        }
                        return;
                    }
                    enrichAuthentication(authentication, value.toString());
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private void enrichAuthentication(Authentication authentication, String sessionId) {
        Object principal = authentication.getPrincipal();
        if (principal instanceof SsoUserPrincipal ssoPrincipal
                && !sessionId.equals(ssoPrincipal.getSsoSessionId())) {
            SsoUserPrincipal enriched = ssoPrincipal.withSessionId(sessionId);
            UsernamePasswordAuthenticationToken replacement = new UsernamePasswordAuthenticationToken(
                    enriched, authentication.getCredentials(), authentication.getAuthorities());
            replacement.setDetails(authentication.getDetails());
            SecurityContextHolder.getContext().setAuthentication(replacement);
        }
    }

    private static boolean wantsHtml(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        return accept == null || accept.contains("text/html");
    }

    private static UUID parse(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
