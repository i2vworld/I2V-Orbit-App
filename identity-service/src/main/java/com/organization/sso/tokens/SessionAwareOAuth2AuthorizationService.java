package com.organization.sso.tokens;

import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;

public class SessionAwareOAuth2AuthorizationService implements OAuth2AuthorizationService {

    private final OAuth2AuthorizationService delegate;
    private final RefreshTokenService refreshTokenService;

    public SessionAwareOAuth2AuthorizationService(OAuth2AuthorizationService delegate,
                                                  RefreshTokenService refreshTokenService) {
        this.delegate = delegate;
        this.refreshTokenService = refreshTokenService;
    }

    @Override
    public void save(OAuth2Authorization authorization) {
        delegate.save(authorization);
        refreshTokenService.recordIssued(authorization);
    }

    @Override
    public void remove(OAuth2Authorization authorization) {
        delegate.remove(authorization);
        refreshTokenService.markAuthorizationRevoked(authorization.getId());
    }

    @Override
    public OAuth2Authorization findById(String id) {
        return delegate.findById(id);
    }

    @Override
    public OAuth2Authorization findByToken(String token, OAuth2TokenType tokenType) {
        OAuth2Authorization authorization = delegate.findByToken(token, tokenType);
        if (authorization == null && OAuth2TokenType.REFRESH_TOKEN.equals(tokenType)) {
            refreshTokenService.detectReuse(token);
        }
        return authorization;
    }
}
