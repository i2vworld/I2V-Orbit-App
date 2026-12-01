package com.organization.sso.security;

import com.organization.sso.audit.AuditService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class CurrentUser {

    public Authentication authentication() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Authentication is required.");
        }
        return authentication;
    }

    public UUID userId() {
        Authentication authentication = authentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            try {
                return UUID.fromString(jwtAuthentication.getToken().getSubject());
            } catch (RuntimeException ex) {
                throw new AccessDeniedException("Invalid token subject.");
            }
        }
        if (authentication.getPrincipal() instanceof SsoUserPrincipal principal) {
            return principal.getUserId();
        }
        throw new AccessDeniedException("Unable to resolve the current user.");
    }

    public UUID userIdOrNull() {
        try {
            return userId();
        } catch (AccessDeniedException ex) {
            return null;
        }
    }

    public String username() {
        Authentication authentication = authentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            String username = jwtAuthentication.getToken().getClaimAsString("preferred_username");
            return username == null ? authentication.getName() : username;
        }
        if (authentication.getPrincipal() instanceof SsoUserPrincipal principal) {
            return principal.getUsername();
        }
        return authentication.getName();
    }

    public String sessionId() {
        Authentication authentication = authentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            return jwtAuthentication.getToken().getClaimAsString("sid");
        }
        if (authentication.getPrincipal() instanceof SsoUserPrincipal principal) {
            return principal.getSsoSessionId();
        }
        return null;
    }

    public AuditService.Actor actor() {
        try {
            return new AuditService.Actor(userId(), username());
        } catch (AccessDeniedException ex) {
            return new AuditService.Actor(null, null);
        }
    }

    public boolean hasPermission(String permission) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals(permission));
    }
}
