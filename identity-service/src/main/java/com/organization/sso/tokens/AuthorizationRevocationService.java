package com.organization.sso.tokens;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Service
public class AuthorizationRevocationService {

    private final OAuth2AuthorizationService authorizationService;
    private final JdbcTemplate jdbcTemplate;

    public AuthorizationRevocationService(OAuth2AuthorizationService authorizationService,
                                          JdbcTemplate jdbcTemplate) {
        this.authorizationService = authorizationService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void revokeIds(Collection<String> authorizationIds) {
        if (authorizationIds == null) {
            return;
        }
        for (String id : authorizationIds) {
            OAuth2Authorization authorization = authorizationService.findById(id);
            if (authorization != null) {
                authorizationService.remove(authorization);
            }
        }
    }

    @Transactional
    public int revokeByClientId(String clientId) {
        List<String> ids = jdbcTemplate.queryForList("""
                SELECT a.id
                FROM oauth2_authorization a
                JOIN oauth2_registered_client c ON c.id = a.registered_client_id
                WHERE c.client_id = ?
                """, String.class, clientId);
        revokeIds(ids);
        return ids.size();
    }

    @Transactional
    public int revokeByUserId(java.util.UUID userId) {
        List<String> ids = jdbcTemplate.queryForList(
                "SELECT id FROM oauth2_authorization WHERE principal_name LIKE ?",
                String.class, userId + "|%");
        revokeIds(ids);
        return ids.size();
    }

    @Transactional
    public int revokeByPrincipalName(String principalName) {
        List<String> ids = jdbcTemplate.queryForList(
                "SELECT id FROM oauth2_authorization WHERE principal_name = ?",
                String.class, principalName);
        revokeIds(ids);
        return ids.size();
    }
}
