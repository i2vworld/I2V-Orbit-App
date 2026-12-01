package com.organization.sso.config;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.organization.sso.applications.OAuthClientRepository;
import com.organization.sso.applications.SsoApplicationRepository;
import com.organization.sso.applications.StatusAwareRegisteredClientRepository;
import com.organization.sso.roles.UserRoleRepository;
import com.organization.sso.security.SsoUserPrincipal;
import com.organization.sso.tokens.RefreshTokenService;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import com.organization.sso.tokens.SessionAwareOAuth2AuthorizationService;
import com.organization.sso.tokens.SigningKeyService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationConsentService;
import org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.JdbcRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Configuration
public class AuthorizationServerConfig {

    @Bean
    public JdbcRegisteredClientRepository jdbcRegisteredClientRepository(JdbcTemplate jdbcTemplate) {
        return new JdbcRegisteredClientRepository(jdbcTemplate);
    }

    @Bean
    @Primary
    public RegisteredClientRepository registeredClientRepository(
            JdbcRegisteredClientRepository jdbcRegisteredClientRepository,
            OAuthClientRepository clientRepository,
            SsoApplicationRepository applicationRepository) {
        return new StatusAwareRegisteredClientRepository(jdbcRegisteredClientRepository,
                clientRepository, applicationRepository);
    }

    @Bean
    public OAuth2AuthorizationService authorizationService(JdbcTemplate jdbcTemplate,
                                                           JdbcRegisteredClientRepository clientRepository,
                                                           RefreshTokenService refreshTokenService) {
        JdbcOAuth2AuthorizationService delegate =
                new com.organization.sso.tokens.SqlServerJdbcOAuth2AuthorizationService(
                        jdbcTemplate, clientRepository);
        return new SessionAwareOAuth2AuthorizationService(delegate, refreshTokenService);
    }

    @Bean
    public OAuth2AuthorizationConsentService authorizationConsentService(
            JdbcTemplate jdbcTemplate, JdbcRegisteredClientRepository clientRepository) {
        return new JdbcOAuth2AuthorizationConsentService(jdbcTemplate, clientRepository);
    }

    @Bean
    public AuthorizationServerSettings authorizationServerSettings(SsoProperties properties) {
        return AuthorizationServerSettings.builder()
                .issuer(properties.getIssuer())
                .build();
    }

    @Bean
    public JWKSource<SecurityContext> jwkSource(SigningKeyService signingKeyService) {
        return (selector, context) -> selector.select(signingKeyService.loadJwkSet());
    }

    @Bean
    public JwtEncoder jwtEncoder(JWKSource<SecurityContext> jwkSource) {
        return new NimbusJwtEncoder(jwkSource);
    }

    @Bean
    public JwtDecoder jwtDecoder(JWKSource<SecurityContext> jwkSource, SsoProperties properties) {
        JWSVerificationKeySelector<SecurityContext> selector =
                new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, jwkSource);
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(selector);
        NimbusJwtDecoder decoder = new NimbusJwtDecoder(processor);
        OAuth2TokenValidator<Jwt> algorithmValidator = jwt -> {
            Object algorithm = jwt.getHeaders().get("alg");
            if (!"RS256".equals(algorithm)) {
                return OAuth2TokenValidatorResult.failure(new OAuth2Error(
                        "invalid_token", "Unexpected signing algorithm", null));
            }
            return OAuth2TokenValidatorResult.success();
        };
        decoder.setJwtValidator(new org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.getIssuer()), algorithmValidator));
        return decoder;
    }

    @Bean
    public OAuth2TokenCustomizer<JwtEncodingContext> jwtCustomizer(
            SigningKeyService signingKeyService,
            SsoUserRepository userRepository,
            UserRoleRepository userRoleRepository) {
        return context -> {
            context.getJwsHeader().keyId(signingKeyService.activeKeyId());
            TokenSubject subject = resolveSubject(context.getPrincipal(), userRepository, userRoleRepository);
            if (subject == null) {
                return;
            }
            JwtClaimsSet.Builder claims = context.getClaims();
            claims.subject(subject.userId().toString());
            claims.id(UUID.randomUUID().toString());
            claims.claim("preferred_username", subject.username());
            if (subject.displayName() != null && !subject.displayName().isBlank()) {
                claims.claim("name", subject.displayName());
            }
            if (subject.email() != null && !subject.email().isBlank()) {
                claims.claim("email", subject.email());
                claims.claim("email_verified", subject.emailVerified());
            }
            claims.claim("roles", new ArrayList<>(subject.roles().stream().sorted().toList()));
            addClaim(claims, "employee_code", subject.employeeCode());
            addClaim(claims, "department", subject.department());
            addClaim(claims, "designation", subject.designation());
            addClaim(claims, "role_name", subject.designation());
            addClaim(claims, "groundops_role_id", subject.groundopsRoleId());
            addClaim(claims, "tenant_id", subject.tenantId());
            addClaim(claims, "tenant_name", subject.tenantName());
            addClaim(claims, "l1_id", subject.l1Id());
            addClaim(claims, "l1_name", subject.l1Name());
            addClaim(claims, "l2_id", subject.l2Id());
            addClaim(claims, "l2_name", subject.l2Name());
            addClaim(claims, "l3_id", subject.l3Id());
            addClaim(claims, "l3_name", subject.l3Name());
            addClaim(claims, "l4_id", subject.l4Id());
            addClaim(claims, "l4_name", subject.l4Name());
            addClaim(claims, "l5_id", subject.l5Id());
            addClaim(claims, "l5_name", subject.l5Name());
            addClaim(claims, "phone_number", subject.mobileNumber());
            claims.claim("account_status", subject.status());
            if (subject.sessionId() != null && !subject.sessionId().isBlank()) {
                claims.claim("sid", subject.sessionId());
            }
            if (context.getRegisteredClient() != null) {
                claims.audience(new ArrayList<>(List.of(context.getRegisteredClient().getClientId())));
            }
        };
    }

    private static void addClaim(JwtClaimsSet.Builder claims, String name, String value) {
        if (value != null && !value.isBlank()) {
            claims.claim(name, value);
        }
    }

    private static TokenSubject resolveSubject(Authentication authentication,
                                               SsoUserRepository userRepository,
                                               UserRoleRepository userRoleRepository) {
        if (authentication == null) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        UUID userId = null;
        String sessionId = null;
        if (principal instanceof SsoUserPrincipal user) {
            userId = user.getUserId();
            sessionId = user.getSsoSessionId();
        } else {
            String composite = null;
            if (principal instanceof org.springframework.security.core.userdetails.UserDetails userDetails) {
                composite = userDetails.getUsername();
            } else if (principal instanceof String value) {
                composite = value;
            }
            if (composite == null || !composite.contains("|")) {
                return null;
            }
            String[] parts = composite.split("\\|", 2);
            try {
                userId = UUID.fromString(parts[0]);
            } catch (IllegalArgumentException ex) {
                return null;
            }
            sessionId = parts.length > 1 ? parts[1] : null;
        }
        SsoUser user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return null;
        }
        List<String> roleCodes = userRoleRepository.findRoleCodesByUserId(userId);
        return new TokenSubject(userId, user.getUsername(), user.getDisplayName(), user.getEmail(),
                user.isEmailVerified(), roleCodes, sessionId, user.getEmployeeCode(),
                user.getDepartment(), user.getDesignation(), user.getGroundopsRoleId(),
                user.getTenantId(), user.getTenantName(), user.getL1Id(), user.getL1Name(),
                user.getL2Id(), user.getL2Name(), user.getL3Id(), user.getL3Name(),
                user.getL4Id(), user.getL4Name(), user.getL5Id(), user.getL5Name(),
                user.getMobileNumber(), user.getStatus().name());
    }

    private record TokenSubject(UUID userId, String username, String displayName, String email,
                                boolean emailVerified, List<String> roles, String sessionId,
                                String employeeCode, String department, String designation,
                                String groundopsRoleId, String tenantId, String tenantName,
                                String l1Id, String l1Name, String l2Id, String l2Name,
                                String l3Id, String l3Name, String l4Id, String l4Name,
                                String l5Id, String l5Name, String mobileNumber, String status) {
    }
}
