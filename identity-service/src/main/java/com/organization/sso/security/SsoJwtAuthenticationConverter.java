package com.organization.sso.security;

import com.organization.sso.sessions.SsoSessionService;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Component
public class SsoJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserAuthorityService authorityService;
    private final SsoSessionService sessionService;

    public SsoJwtAuthenticationConverter(UserAuthorityService authorityService,
                                         SsoSessionService sessionService) {
        this.authorityService = authorityService;
        this.sessionService = sessionService;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UUID userId;
        try {
            userId = UUID.fromString(jwt.getSubject());
        } catch (RuntimeException ex) {
            throw new BadCredentialsException("Invalid token subject");
        }
        String sid = jwt.getClaimAsString("sid");
        if (sid != null) {
            try {
                UUID sessionId = UUID.fromString(sid);
                if (!sessionService.isActive(sessionId)) {
                    throw new BadCredentialsException("The SSO session is no longer active");
                }
            } catch (IllegalArgumentException ex) {
                throw new BadCredentialsException("Invalid session claim");
            }
        }
        UserAuthorityService.LoadedAuthorities loaded = authorityService.load(userId);
        List<GrantedAuthority> authorities = new ArrayList<>(loaded.authorities());
        Object scopeClaim = jwt.getClaim("scope");
        if (scopeClaim instanceof Collection<?> scopes) {
            for (Object scope : scopes) {
                if (scope != null) {
                    authorities.add(new SimpleGrantedAuthority("SCOPE_" + scope));
                }
            }
        } else if (scopeClaim instanceof String scopes) {
            for (String scope : scopes.split("\\s+")) {
                if (!scope.isBlank()) {
                    authorities.add(new SimpleGrantedAuthority("SCOPE_" + scope));
                }
            }
        }
        String username = jwt.getClaimAsString("preferred_username");
        return new JwtAuthenticationToken(jwt, authorities,
                username == null ? jwt.getSubject() : username);
    }
}
