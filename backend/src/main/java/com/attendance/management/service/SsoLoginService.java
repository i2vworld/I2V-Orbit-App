package com.attendance.management.service;

import com.attendance.management.dto.LoginUserDto;
import com.attendance.management.dto.SsoExchangeRequest;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.JwtService;
import com.organization.sso.config.SsoProperties;
import com.organization.sso.users.AccountStatus;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Backend-for-frontend bridge between the OIDC authorization code and the
 * existing GroundOps JWT session.
 *
 * <p>The browser never receives the OIDC client secret. The React callback
 * sends only the one-time code and PKCE verifier here; this service exchanges
 * the code with the OIDC token endpoint and returns a GroundOps JWT.</p>
 */
@Service
public class SsoLoginService {

    private static final Logger log = LoggerFactory.getLogger(SsoLoginService.class);

    private final SsoProperties properties;
    private final JwtDecoder jwtDecoder;
    private final JwtService jwtService;
    private final SsoUserRepository ssoUserRepository;
    private final RestClient restClient = RestClient.create();

    public SsoLoginService(SsoProperties properties,
                           JwtDecoder jwtDecoder,
                           JwtService jwtService,
                           SsoUserRepository ssoUserRepository) {
        this.properties = properties;
        this.jwtDecoder = jwtDecoder;
        this.jwtService = jwtService;
        this.ssoUserRepository = ssoUserRepository;
    }

    public LoginUserDto exchange(SsoExchangeRequest request) {
        if (request == null
                || request.code() == null || request.code().isBlank()
                || request.codeVerifier() == null || request.codeVerifier().isBlank()) {
            throw new InvalidCredentialsException();
        }

        SsoProperties.GroundOpsClient client = properties.getBootstrap().getGroundopsClient();
        String redirectUri = request.redirectUri();
        if (redirectUri == null || !client.getRedirectUris().contains(redirectUri)) {
            log.warn("SSO exchange rejected: redirect URI is not registered");
            throw new InvalidCredentialsException();
        }
        if (client.getClientSecret() == null || client.getClientSecret().isBlank()) {
            throw new IllegalStateException("SSO_GROUNDOPS_CLIENT_SECRET is not configured.");
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", request.code());
        form.add("redirect_uri", redirectUri);
        form.add("client_id", client.getClientId());
        form.add("client_secret", client.getClientSecret());
        form.add("code_verifier", request.codeVerifier());

        Map<String, Object> tokenResponse;
        try {
            tokenResponse = restClient.post()
                    .uri(trimTrailingSlash(properties.getIssuer()) + "/oauth2/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
        } catch (RestClientException ex) {
            log.warn("SSO token exchange failed: {}", ex.getClass().getSimpleName());
            throw new InvalidCredentialsException();
        }

        Object accessTokenValue = tokenResponse == null ? null : tokenResponse.get("access_token");
        if (!(accessTokenValue instanceof String accessToken) || accessToken.isBlank()) {
            throw new InvalidCredentialsException();
        }

        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(accessToken);
        } catch (JwtException | IllegalArgumentException ex) {
            log.warn("SSO token validation failed: {}", ex.getClass().getSimpleName());
            throw new InvalidCredentialsException();
        }
        if (!jwt.getAudience().contains(client.getClientId())) {
            log.warn("SSO token audience mismatch: expected {}", client.getClientId());
            throw new InvalidCredentialsException();
        }

        String username = jwt.getClaimAsString("preferred_username");
        if (username == null || username.isBlank()) {
            log.warn("SSO token has no preferred_username");
            throw new InvalidCredentialsException();
        }
        SsoUser user = ssoUserRepository.findByUsernameIgnoreCase(username.trim())
                .orElseThrow(() -> {
                    log.warn("SSO user not found locally: {}", username);
                    return new InvalidCredentialsException();
                });
        if (user.getStatus() != AccountStatus.ACTIVE || user.isAccountLocked()) {
            log.warn("SSO user is not active: {} status={}", username, user.getStatus());
            throw new InvalidCredentialsException();
        }

        String displayName = jwt.getClaimAsString("name");
        if (displayName == null || displayName.isBlank()) {
            displayName = user.getDisplayName() == null || user.getDisplayName().isBlank()
                    ? username.trim() : user.getDisplayName();
        }
        String role = resolveGroundOpsRole(jwt, user);
        long expiresAt = jwtService.expiresAtEpochMillis();
        String groundOpsToken = jwtService.issueToken(
                jwt.getSubject(), username.trim(), role, expiresAt);

        return new LoginUserDto(
                jwt.getSubject(),
                username.trim(),
                displayName,
                role,
                groundOpsToken,
                "Bearer",
                expiresAt,
                EmployeeAvatarService.AVATAR_ENDPOINT);
    }

    private static String resolveGroundOpsRole(Jwt jwt, SsoUser user) {
        List<String> roles = roles(jwt);
        if (roles.stream().anyMatch(SsoLoginService::isAdministratorRole)) {
            return "Admin";
        }
        String role = jwt.getClaimAsString("role_name");
        if (role == null || role.isBlank()) {
            role = user.getDesignation();
        }
        if (role != null && !role.isBlank()) {
            return role.trim();
        }
        for (String value : roles) {
            if (value.regionMatches(true, 0, "GROUNDOPS_", 0, 11)) {
                return value.substring(11).replace('_', ' ').trim();
            }
        }
        return "Employee";
    }

    private static boolean isAdministratorRole(String role) {
        return "SUPER_ADMIN".equalsIgnoreCase(role)
                || "GROUNDOPS_ADMIN".equalsIgnoreCase(role)
                || "GROUNDOPS_ADMINISTRATOR".equalsIgnoreCase(role);
    }

    private static List<String> roles(Jwt jwt) {
        Object roles = jwt.getClaim("roles");
        if (roles instanceof Collection<?> values) {
            return values.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    private static String trimTrailingSlash(String value) {
        return value == null ? "" : value.replaceAll("/+$", "");
    }
}
