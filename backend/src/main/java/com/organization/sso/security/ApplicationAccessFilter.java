package com.organization.sso.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.organization.sso.applications.AccessMode;
import com.organization.sso.applications.ApplicationStatus;
import com.organization.sso.applications.OAuthClient;
import com.organization.sso.applications.OAuthClientRepository;
import com.organization.sso.applications.SsoApplication;
import com.organization.sso.applications.SsoApplicationRepository;
import com.organization.sso.roles.GrantStatus;
import com.organization.sso.roles.UserApplicationAccessRepository;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Enforces application-level authorization at the OIDC authorization endpoint.
 *
 * <p>Each application chooses its access mode: Admin-only, all active
 * employees, or selected employees with an ACTIVE
 * {@code sso_user_application_access} grant. GroundOps attendance uses
 * Admin-only. SUPER_ADMIN bypasses the application checks for administration.</p>
 */
public class ApplicationAccessFilter extends OncePerRequestFilter {

    private static final String AUTHORIZE_PATH = "/oauth2/authorize";
    private static final String SUPER_ADMIN = "SUPER_ADMIN";
    private static final Logger log = LoggerFactory.getLogger(ApplicationAccessFilter.class);

    private final OAuthClientRepository clientRepository;
    private final SsoApplicationRepository applicationRepository;
    private final UserApplicationAccessRepository accessRepository;
    private final SsoUserRepository userRepository;
    private final RegisteredClientRepository registeredClientRepository;
    private final ObjectMapper objectMapper;

    public ApplicationAccessFilter(OAuthClientRepository clientRepository,
                                   SsoApplicationRepository applicationRepository,
                                   UserApplicationAccessRepository accessRepository,
                                   SsoUserRepository userRepository,
                                   RegisteredClientRepository registeredClientRepository,
                                   ObjectMapper objectMapper) {
        this.clientRepository = clientRepository;
        this.applicationRepository = applicationRepository;
        this.accessRepository = accessRepository;
        this.userRepository = userRepository;
        this.registeredClientRepository = registeredClientRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !AUTHORIZE_PATH.equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            filterChain.doFilter(request, response);
            return;
        }

        Set<String> roles = authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .map(authority -> authority.startsWith("ROLE_")
                        ? authority.substring(5) : authority)
                .collect(Collectors.toSet());

        String clientId = request.getParameter("client_id");
        if (clientId == null || clientId.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        OAuthClient client = clientRepository.findByClientId(clientId).orElse(null);
        if (client == null || client.getStatus() != ApplicationStatus.ACTIVE) {
            // Let Spring Authorization Server return the standard invalid_client error.
            filterChain.doFilter(request, response);
            return;
        }

        if (isSuperAdmin(roles)) {
            filterChain.doFilter(request, response);
            return;
        }

        SsoApplication application = applicationRepository
                .findById(client.getApplicationId())
                .orElse(null);
        if (application == null) {
            // Let Spring Authorization Server handle a client without an application row.
            filterChain.doFilter(request, response);
            return;
        }

        AccessMode accessMode = application.getAccessMode() == null
                ? AccessMode.SELECTED_EMPLOYEES : application.getAccessMode();
        boolean allowed = switch (accessMode) {
            case ALL_EMPLOYEES -> true;
            case ADMIN_ONLY -> isGroundOpsAdmin(roles);
            case SELECTED_EMPLOYEES -> hasApplicationGrant(authentication, client);
        };
        if (!allowed) {
            log.info("SSO authorize denied: application={} mode={} user={} roles={}",
                    application.getApplicationCode(), accessMode, authentication.getName(), roles);
            deny(request, response, clientId);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isSuperAdmin(Set<String> roles) {
        return roles.stream().anyMatch(role -> SUPER_ADMIN.equalsIgnoreCase(role));
    }

    private boolean isGroundOpsAdmin(Set<String> roles) {
        return roles.stream().anyMatch(role ->
                "GROUNDOPS_ADMIN".equalsIgnoreCase(role)
                        || "GROUNDOPS_ADMINISTRATOR".equalsIgnoreCase(role));
    }

    private boolean hasApplicationGrant(Authentication authentication, OAuthClient client) {
        UUID userId = resolveUserId(authentication);
        return userId != null && accessRepository.existsByUserIdAndApplicationIdAndStatus(
                userId, client.getApplicationId(), GrantStatus.ACTIVE);
    }

    private UUID resolveUserId(Authentication authentication) {
        if (authentication.getPrincipal() instanceof SsoUserPrincipal principal) {
            return principal.getUserId();
        }

        String username = authentication.getName();
        if (username == null || username.isBlank()) {
            return null;
        }
        int separator = username.indexOf('|');
        String value = separator > 0 ? username.substring(0, separator) : username;
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ignored) {
            return userRepository.findByUsernameIgnoreCase(value)
                    .map(SsoUser::getId)
                    .orElse(null);
        }
    }

    private void deny(HttpServletRequest request,
                      HttpServletResponse response,
                      String clientId) throws IOException {
        String redirectUri = request.getParameter("redirect_uri");
        String state = request.getParameter("state");

        RegisteredClient registeredClient = registeredClientRepository.findByClientId(clientId);
        if (registeredClient != null
                && redirectUri != null
                && registeredClient.getRedirectUris().contains(redirectUri)) {
            UriComponentsBuilder redirect = UriComponentsBuilder.fromUriString(redirectUri)
                    .queryParam("error", "access_denied")
                    .queryParam("error_description",
                            "The user is not authorized to use this application.");
            if (state != null && !state.isBlank()) {
                redirect.queryParam("state", state);
            }
            response.sendRedirect(redirect.build().encode().toUriString());
            return;
        }

        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType("application/problem+json");
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                "The user is not authorized to use this application.");
        problem.setTitle("ACCESS_DENIED");
        problem.setType(URI.create("https://attendance.local/problems/403"));
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
