package com.organization.sso.applications;

import com.organization.sso.applications.dto.ApplicationResponse;
import com.organization.sso.applications.dto.CreateApplicationRequest;
import com.organization.sso.applications.dto.UpdateApplicationRequest;
import com.organization.sso.applications.dto.UpdateRedirectUrisRequest;
import com.organization.sso.audit.AuditService;
import com.organization.sso.common.HashUtils;
import com.organization.sso.common.PageResponse;
import com.organization.sso.config.SsoProperties;
import com.organization.sso.exceptions.BadRequestException;
import com.organization.sso.exceptions.ConflictException;
import com.organization.sso.exceptions.NotFoundException;
import com.organization.sso.tokens.AuthorizationRevocationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.server.authorization.client.JdbcRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.OAuth2TokenFormat;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ApplicationService {

    private static final Set<String> ALLOWED_SCOPES = Set.of(
            "openid", "profile", "email", "offline_access", "roles", "api.read", "api.write");
    private static final Set<String> ALLOWED_GRANT_TYPES = Set.of(
            "authorization_code", "refresh_token", "client_credentials");

    private final SsoApplicationRepository applicationRepository;
    private final OAuthClientRepository clientRepository;
    private final ClientRedirectUriRepository redirectUriRepository;
    private final JdbcRegisteredClientRepository jdbcRegisteredClientRepository;
    private final RedirectUriValidator redirectUriValidator;
    private final PasswordEncoder passwordEncoder;
    private final AuthorizationRevocationService authorizationRevocationService;
    private final AuditService auditService;
    private final SsoProperties properties;
    private final Clock clock;

    public ApplicationService(SsoApplicationRepository applicationRepository,
                              OAuthClientRepository clientRepository,
                              ClientRedirectUriRepository redirectUriRepository,
                              JdbcRegisteredClientRepository jdbcRegisteredClientRepository,
                              RedirectUriValidator redirectUriValidator,
                              PasswordEncoder passwordEncoder,
                              AuthorizationRevocationService authorizationRevocationService,
                              AuditService auditService,
                              SsoProperties properties,
                              Clock clock) {
        this.applicationRepository = applicationRepository;
        this.clientRepository = clientRepository;
        this.redirectUriRepository = redirectUriRepository;
        this.jdbcRegisteredClientRepository = jdbcRegisteredClientRepository;
        this.redirectUriValidator = redirectUriValidator;
        this.passwordEncoder = passwordEncoder;
        this.authorizationRevocationService = authorizationRevocationService;
        this.auditService = auditService;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public CreatedApplication create(CreateApplicationRequest request, AuditService.Actor actor) {
        String code = normalizeCode(request.applicationCode());
        if (applicationRepository.existsByApplicationCodeIgnoreCase(code)) {
            throw new ConflictException("The application code is already registered.");
        }
        List<String> redirectUris = redirectUriValidator.validateRedirectUris(request.redirectUris());
        List<String> postLogoutUris = redirectUriValidator.validatePostLogoutUris(
                request.postLogoutRedirectUris());
        String backchannelUri = redirectUriValidator.validateBackchannelUri(request.backchannelLogoutUri());
        List<String> scopes = normalizeScopes(request.scopes());
        List<String> grantTypes = normalizeGrantTypes(request.grantTypes(), request.applicationType());
        String clientId = resolveClientId(request.clientId());
        String generatedSecret = null;
        if (request.applicationType() == ApplicationType.CONFIDENTIAL_CLIENT) {
            if (request.clientSecret() != null && !request.clientSecret().isBlank()) {
                if (request.clientSecret().length() < 16) {
                    throw new BadRequestException("Client secrets must contain at least 16 characters.");
                }
                generatedSecret = request.clientSecret();
            } else {
                generatedSecret = HashUtils.randomToken(32);
            }
        }

        SsoApplication application = new SsoApplication();
        application.setApplicationName(request.applicationName().trim());
        application.setApplicationCode(code);
        application.setApplicationType(request.applicationType());
        application.setAccessMode(request.accessMode() == null
                ? AccessMode.SELECTED_EMPLOYEES : request.accessMode());
        application.setDescription(trimToNull(request.description()));
        application.setStatus(ApplicationStatus.ACTIVE);
        application.setAccessTokenTtlSeconds(valueOrDefault(request.accessTokenTtlSeconds(), 900));
        application.setRefreshTokenTtlSeconds(valueOrDefault(request.refreshTokenTtlSeconds(), 28800));
        application.setIdTokenTtlSeconds(valueOrDefault(request.idTokenTtlSeconds(), 900));
        application = applicationRepository.save(application);

        OAuthClient client = new OAuthClient();
        client.setApplicationId(application.getId());
        client.setClientId(clientId);
        client.setClientName(application.getApplicationName());
        client.setRequirePkce(true);
        client.setRequireConsent(Boolean.TRUE.equals(request.requireConsent()));
        client.setBackchannelLogoutUri(backchannelUri);
        client.setStatus(ApplicationStatus.ACTIVE);
        client = clientRepository.save(client);
        saveRedirectUris(client.getId(), redirectUris, postLogoutUris);

        String encodedSecret = generatedSecret == null ? null : passwordEncoder.encode(generatedSecret);
        RegisteredClient registeredClient = buildRegisteredClient(application, client, encodedSecret,
                Instant.now(clock), redirectUris, postLogoutUris, scopes, grantTypes);
        jdbcRegisteredClientRepository.save(registeredClient);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("code", code);
        details.put("clientId", clientId);
        details.put("type", request.applicationType());
        details.put("accessMode", application.getAccessMode());
        details.put("scopes", scopes);
        details.put("grantTypes", grantTypes);
        auditService.success("APPLICATION_REGISTERED", actor.userId(), actor.username(),
                "APPLICATION", application.getId().toString(), null, details);
        return new CreatedApplication(toResponse(application, client), generatedSecret);
    }

    @Transactional
    public ApplicationResponse update(UUID applicationId, UpdateApplicationRequest request,
                                      AuditService.Actor actor) {
        SsoApplication application = findApplication(applicationId);
        OAuthClient client = findPrimaryClient(applicationId);
        RegisteredClient registeredClient = jdbcRegisteredClientRepository.findById(client.getId().toString());
        if (registeredClient == null) {
            throw new NotFoundException("OAuth client registration was not found.");
        }
        List<String> changes = new ArrayList<>();
        if (request.applicationName() != null && !request.applicationName().isBlank()) {
            application.setApplicationName(request.applicationName().trim());
            client.setClientName(application.getApplicationName());
            changes.add("applicationName");
        }
        if (request.accessMode() != null) {
            application.setAccessMode(request.accessMode());
            changes.add("accessMode");
        }
        if (request.description() != null) {
            application.setDescription(trimToNull(request.description()));
            changes.add("description");
        }
        if (request.accessTokenTtlSeconds() != null) {
            application.setAccessTokenTtlSeconds(request.accessTokenTtlSeconds());
            changes.add("accessTokenTtlSeconds");
        }
        if (request.refreshTokenTtlSeconds() != null) {
            application.setRefreshTokenTtlSeconds(request.refreshTokenTtlSeconds());
            changes.add("refreshTokenTtlSeconds");
        }
        if (request.idTokenTtlSeconds() != null) {
            application.setIdTokenTtlSeconds(request.idTokenTtlSeconds());
            changes.add("idTokenTtlSeconds");
        }
        if (request.requireConsent() != null) {
            client.setRequireConsent(request.requireConsent());
            changes.add("requireConsent");
        }
        if (request.backchannelLogoutUri() != null) {
            client.setBackchannelLogoutUri(
                    redirectUriValidator.validateBackchannelUri(request.backchannelLogoutUri()));
            changes.add("backchannelLogoutUri");
        }

        List<String> redirectUris = redirectUriRepository
                .findByOauthClientIdAndUriTypeOrderByCreatedAtAsc(client.getId(), RedirectUriType.REDIRECT)
                .stream().map(ClientRedirectUri::getUri).toList();
        List<String> postLogoutUris = redirectUriRepository
                .findByOauthClientIdAndUriTypeOrderByCreatedAtAsc(client.getId(), RedirectUriType.POST_LOGOUT)
                .stream().map(ClientRedirectUri::getUri).toList();

        List<String> scopes = request.scopes() == null ? registeredClient.getScopes().stream().toList()
                : normalizeScopes(request.scopes());
        if (request.scopes() != null) {
            changes.add("scopes");
        }
        List<String> grantTypes = request.grantTypes() == null
                ? registeredClient.getAuthorizationGrantTypes().stream()
                .map(AuthorizationGrantType::getValue).toList()
                : normalizeGrantTypes(request.grantTypes(), application.getApplicationType());
        if (request.grantTypes() != null) {
            changes.add("grantTypes");
        }
        application = applicationRepository.save(application);
        client = clientRepository.save(client);

        RegisteredClient updated = buildRegisteredClient(application, client,
                registeredClient.getClientSecret(), registeredClient.getClientIdIssuedAt(),
                redirectUris, postLogoutUris, scopes, grantTypes);
        jdbcRegisteredClientRepository.save(updated);
        auditService.success("APPLICATION_UPDATED", actor.userId(), actor.username(),
                "APPLICATION", applicationId.toString(), null, Map.of("changedFields", changes));
        return toResponse(application, client);
    }

    @Transactional
    public ApplicationResponse updateRedirectUris(UUID applicationId, UpdateRedirectUrisRequest request,
                                                  AuditService.Actor actor) {
        SsoApplication application = findApplication(applicationId);
        OAuthClient client = findPrimaryClient(applicationId);
        RegisteredClient registeredClient = jdbcRegisteredClientRepository.findById(client.getId().toString());
        if (registeredClient == null) {
            throw new NotFoundException("OAuth client registration was not found.");
        }
        List<String> redirectUris = redirectUriValidator.validateRedirectUris(request.redirectUris());
        List<String> postLogoutUris = redirectUriValidator.validatePostLogoutUris(
                request.postLogoutRedirectUris());
        redirectUriRepository.deleteByOauthClientIdAndUriType(client.getId(), RedirectUriType.REDIRECT);
        redirectUriRepository.deleteByOauthClientIdAndUriType(client.getId(), RedirectUriType.POST_LOGOUT);
        saveRedirectUris(client.getId(), redirectUris, postLogoutUris);

        RegisteredClient updated = buildRegisteredClient(application, client,
                registeredClient.getClientSecret(), registeredClient.getClientIdIssuedAt(),
                redirectUris, postLogoutUris,
                registeredClient.getScopes().stream().toList(),
                registeredClient.getAuthorizationGrantTypes().stream()
                        .map(AuthorizationGrantType::getValue).toList());
        jdbcRegisteredClientRepository.save(updated);
        auditService.success("APPLICATION_REDIRECT_URIS_UPDATED", actor.userId(), actor.username(),
                "APPLICATION", applicationId.toString(), null,
                Map.of("redirectUris", redirectUris, "postLogoutRedirectUris", postLogoutUris));
        return toResponse(application, client);
    }

    @Transactional
    public ApplicationResponse changeStatus(UUID applicationId, ApplicationStatus status,
                                            AuditService.Actor actor) {
        SsoApplication application = findApplication(applicationId);
        OAuthClient client = findPrimaryClient(applicationId);
        application.setStatus(status);
        client.setStatus(status);
        applicationRepository.save(application);
        clientRepository.save(client);
        int revoked = 0;
        if (status == ApplicationStatus.INACTIVE) {
            revoked = authorizationRevocationService.revokeByClientId(client.getClientId());
        }
        auditService.success(status == ApplicationStatus.ACTIVE
                        ? "APPLICATION_ACTIVATED" : "APPLICATION_DEACTIVATED",
                actor.userId(), actor.username(), "APPLICATION", applicationId.toString(), null,
                Map.of("clientId", client.getClientId(), "revokedAuthorizations", revoked));
        return toResponse(application, client);
    }

    @Transactional
    public String rotateSecret(UUID applicationId, AuditService.Actor actor) {
        SsoApplication application = findApplication(applicationId);
        if (application.getApplicationType() != ApplicationType.CONFIDENTIAL_CLIENT) {
            throw new BadRequestException("Public clients do not have a client secret.");
        }
        OAuthClient client = findPrimaryClient(applicationId);
        RegisteredClient registeredClient = jdbcRegisteredClientRepository.findById(client.getId().toString());
        if (registeredClient == null) {
            throw new NotFoundException("OAuth client registration was not found.");
        }
        String secret = HashUtils.randomToken(32);
        List<String> redirectUris = redirectUriRepository
                .findByOauthClientIdAndUriTypeOrderByCreatedAtAsc(client.getId(), RedirectUriType.REDIRECT)
                .stream().map(ClientRedirectUri::getUri).toList();
        List<String> postLogoutUris = redirectUriRepository
                .findByOauthClientIdAndUriTypeOrderByCreatedAtAsc(client.getId(), RedirectUriType.POST_LOGOUT)
                .stream().map(ClientRedirectUri::getUri).toList();
        RegisteredClient updated = buildRegisteredClient(application, client,
                passwordEncoder.encode(secret), registeredClient.getClientIdIssuedAt(),
                redirectUris, postLogoutUris,
                registeredClient.getScopes().stream().toList(),
                registeredClient.getAuthorizationGrantTypes().stream()
                        .map(AuthorizationGrantType::getValue).toList());
        jdbcRegisteredClientRepository.save(updated);
        int revoked = authorizationRevocationService.revokeByClientId(client.getClientId());
        auditService.success("CLIENT_SECRET_ROTATED", actor.userId(), actor.username(),
                "APPLICATION", applicationId.toString(), null,
                Map.of("clientId", client.getClientId(), "revokedAuthorizations", revoked));
        return secret;
    }

    @Transactional
    public void ensureBootstrapClient(String applicationCode, String clientId, String clientSecret,
                                      List<String> redirectUris, List<String> postLogoutUris) {
        SsoApplication application = applicationRepository
                .findByApplicationCodeIgnoreCase(applicationCode)
                .orElseThrow(() -> new IllegalStateException(
                        "Application " + applicationCode + " was not found for bootstrap."));
        if (clientRepository.existsByApplicationId(application.getId())) {
            syncBootstrapRedirectUris(application.getId(), redirectUris, postLogoutUris);
            return;
        }
        if (clientSecret == null || clientSecret.length() < 16) {
            throw new IllegalStateException(
                    "A client secret of at least 16 characters is required to bootstrap " + clientId + ".");
        }
        List<String> redirects = redirectUriValidator.validateRedirectUris(redirectUris);
        List<String> logoutRedirects = redirectUriValidator.validatePostLogoutUris(postLogoutUris);
        String resolvedClientId = resolveClientId(clientId);
        List<String> scopes = List.of("openid", "profile", "email", "offline_access");
        List<String> grantTypes = List.of("authorization_code", "refresh_token");

        OAuthClient client = new OAuthClient();
        client.setApplicationId(application.getId());
        client.setClientId(resolvedClientId);
        client.setClientName(application.getApplicationName());
        client.setRequirePkce(true);
        client.setRequireConsent(false);
        client.setStatus(ApplicationStatus.ACTIVE);
        client = clientRepository.save(client);
        saveRedirectUris(client.getId(), redirects, logoutRedirects);
        RegisteredClient registeredClient = buildRegisteredClient(application, client,
                passwordEncoder.encode(clientSecret), Instant.now(clock), redirects,
                logoutRedirects, scopes, grantTypes);
        jdbcRegisteredClientRepository.save(registeredClient);
        auditService.success("APPLICATION_BOOTSTRAPPED", null, "system", "APPLICATION",
                application.getId().toString(), null, Map.of("clientId", resolvedClientId));
    }

    private void syncBootstrapRedirectUris(UUID applicationId,
                                           List<String> configuredRedirectUris,
                                           List<String> configuredPostLogoutUris) {
        if (configuredRedirectUris == null || configuredRedirectUris.isEmpty()) {
            return;
        }
        OAuthClient client = findPrimaryClient(applicationId);
        List<String> existingRedirects = redirectUriRepository
                .findByOauthClientIdAndUriTypeOrderByCreatedAtAsc(
                        client.getId(), RedirectUriType.REDIRECT)
                .stream().map(ClientRedirectUri::getUri).toList();
        List<String> existingLogoutRedirects = redirectUriRepository
                .findByOauthClientIdAndUriTypeOrderByCreatedAtAsc(
                        client.getId(), RedirectUriType.POST_LOGOUT)
                .stream().map(ClientRedirectUri::getUri).toList();

        LinkedHashSet<String> redirects = new LinkedHashSet<>(existingRedirects);
        redirects.addAll(redirectUriValidator.validateRedirectUris(configuredRedirectUris));
        LinkedHashSet<String> logoutRedirects = new LinkedHashSet<>(existingLogoutRedirects);
        logoutRedirects.addAll(redirectUriValidator.validatePostLogoutUris(configuredPostLogoutUris));

        if (redirects.size() == existingRedirects.size()
                && logoutRedirects.size() == existingLogoutRedirects.size()) {
            return;
        }
        updateRedirectUris(applicationId,
                new UpdateRedirectUrisRequest(new ArrayList<>(redirects),
                        new ArrayList<>(logoutRedirects)),
                new AuditService.Actor(null, "system"));
    }

    @Transactional(readOnly = true)
    public PageResponse<ApplicationResponse> list(String query, ApplicationStatus status, Pageable pageable) {
        Page<SsoApplication> page = applicationRepository.search(
                query == null ? null : query.trim(), status, pageable);
        return PageResponse.from(page, this::toResponse);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse get(UUID applicationId) {
        SsoApplication application = findApplication(applicationId);
        OAuthClient client = clientRepository
                .findFirstByApplicationIdOrderByCreatedAtAsc(applicationId)
                .orElse(null);
        return toResponse(application, client);
    }

    private ApplicationResponse toResponse(SsoApplication application) {
        OAuthClient client = clientRepository
                .findFirstByApplicationIdOrderByCreatedAtAsc(application.getId())
                .orElse(null);
        return toResponse(application, client);
    }

    @Transactional(readOnly = true)
    public SsoApplication findApplication(UUID applicationId) {
        return applicationRepository.findById(applicationId)
                .orElseThrow(() -> new NotFoundException("Application not found."));
    }

    private OAuthClient findPrimaryClient(UUID applicationId) {
        return clientRepository.findFirstByApplicationIdOrderByCreatedAtAsc(applicationId)
                .orElseThrow(() -> new NotFoundException("OAuth client registration was not found."));
    }

    private void saveRedirectUris(UUID oauthClientId, List<String> redirectUris, List<String> postLogoutUris) {
        for (String uri : redirectUris) {
            ClientRedirectUri entity = new ClientRedirectUri();
            entity.setOauthClientId(oauthClientId);
            entity.setUri(uri);
            entity.setUriHash(HashUtils.sha256Hex(uri));
            entity.setUriType(RedirectUriType.REDIRECT);
            redirectUriRepository.save(entity);
        }
        for (String uri : postLogoutUris) {
            ClientRedirectUri entity = new ClientRedirectUri();
            entity.setOauthClientId(oauthClientId);
            entity.setUri(uri);
            entity.setUriHash(HashUtils.sha256Hex(uri));
            entity.setUriType(RedirectUriType.POST_LOGOUT);
            redirectUriRepository.save(entity);
        }
    }

    private RegisteredClient buildRegisteredClient(SsoApplication application,
                                                   OAuthClient client,
                                                   String encodedSecret,
                                                   Instant issuedAt,
                                                   List<String> redirectUris,
                                                   List<String> postLogoutUris,
                                                   List<String> scopes,
                                                   List<String> grantTypes) {
        RegisteredClient.Builder builder = RegisteredClient.withId(client.getId().toString())
                .clientId(client.getClientId())
                .clientIdIssuedAt(issuedAt)
                .clientName(client.getClientName())
                .clientSettings(ClientSettings.builder()
                        .requireProofKey(true)
                        .requireAuthorizationConsent(client.isRequireConsent())
                        .build())
                .tokenSettings(TokenSettings.builder()
                        .accessTokenTimeToLive(Duration.ofSeconds(application.getAccessTokenTtlSeconds()))
                        .refreshTokenTimeToLive(Duration.ofSeconds(application.getRefreshTokenTtlSeconds()))
                        .authorizationCodeTimeToLive(Duration.ofMinutes(5))
                        .reuseRefreshTokens(false)
                        .accessTokenFormat(OAuth2TokenFormat.SELF_CONTAINED)
                        .idTokenSignatureAlgorithm(SignatureAlgorithm.RS256)
                        .build());

        if (application.getApplicationType() == ApplicationType.PUBLIC_CLIENT) {
            builder.clientAuthenticationMethod(ClientAuthenticationMethod.NONE);
            if (encodedSecret != null) {
                throw new BadRequestException("Public clients must not have a client secret.");
            }
        } else {
            if (encodedSecret == null || encodedSecret.isBlank()) {
                throw new BadRequestException("Confidential clients require a client secret.");
            }
            builder.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                    .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                    .clientSecret(encodedSecret);
        }
        for (String uri : redirectUris) {
            builder.redirectUri(uri);
        }
        for (String uri : postLogoutUris) {
            builder.postLogoutRedirectUri(uri);
        }
        for (String scope : scopes) {
            builder.scope(scope);
        }
        for (String grantType : grantTypes) {
            builder.authorizationGrantType(toGrantType(grantType));
        }
        return builder.build();
    }

    private ApplicationResponse toResponse(SsoApplication application, OAuthClient client) {
        RegisteredClient registeredClient = client == null ? null
                : jdbcRegisteredClientRepository.findById(client.getId().toString());
        List<String> scopes = registeredClient == null ? List.of()
                : registeredClient.getScopes().stream().sorted().toList();
        List<String> grantTypes = registeredClient == null ? List.of()
                : registeredClient.getAuthorizationGrantTypes().stream()
                .map(AuthorizationGrantType::getValue).sorted().toList();
        List<String> redirectUris = client == null ? List.of() : redirectUriRepository
                .findByOauthClientIdAndUriTypeOrderByCreatedAtAsc(client.getId(), RedirectUriType.REDIRECT)
                .stream().map(ClientRedirectUri::getUri).toList();
        List<String> postLogoutUris = client == null ? List.of() : redirectUriRepository
                .findByOauthClientIdAndUriTypeOrderByCreatedAtAsc(client.getId(), RedirectUriType.POST_LOGOUT)
                .stream().map(ClientRedirectUri::getUri).toList();
        return new ApplicationResponse(
                application.getId(),
                application.getApplicationName(),
                application.getApplicationCode(),
                application.getApplicationType(),
                application.getAccessMode(),
                application.getDescription(),
                application.getStatus(),
                client == null ? null : client.getId(),
                client == null ? null : client.getClientId(),
                client != null && client.isRequirePkce(),
                client != null && client.isRequireConsent(),
                client == null ? null : client.getBackchannelLogoutUri(),
                redirectUris,
                postLogoutUris,
                scopes,
                grantTypes,
                application.getAccessTokenTtlSeconds(),
                application.getRefreshTokenTtlSeconds(),
                application.getIdTokenTtlSeconds(),
                application.getCreatedAt(),
                application.getUpdatedAt());
    }

    private String resolveClientId(String requested) {
        String base = requested == null || requested.isBlank()
                ? "app_" + HashUtils.randomHex(12) : requested.trim();
        String candidate = base;
        int suffix = 1;
        while (clientRepository.existsByClientId(candidate)) {
            candidate = base + "_" + suffix++;
        }
        return candidate;
    }

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private List<String> normalizeScopes(List<String> requested) {
        List<String> scopes = requested == null || requested.isEmpty()
                ? new ArrayList<>(List.of("openid", "profile", "email", "offline_access"))
                : new ArrayList<>(requested.stream().map(String::trim).toList());
        scopes = new ArrayList<>(new LinkedHashSet<>(scopes));
        for (String scope : scopes) {
            if (!ALLOWED_SCOPES.contains(scope)) {
                throw new BadRequestException("Unsupported scope: " + scope);
            }
        }
        if (!scopes.contains("openid")) {
            throw new BadRequestException("The openid scope is required for an OIDC application.");
        }
        return scopes;
    }

    private List<String> normalizeGrantTypes(List<String> requested, ApplicationType type) {
        List<String> grants = requested == null || requested.isEmpty()
                ? new ArrayList<>(List.of("authorization_code", "refresh_token"))
                : new ArrayList<>(requested.stream().map(String::trim).toList());
        grants = new ArrayList<>(new LinkedHashSet<>(grants));
        for (String grant : grants) {
            if (!ALLOWED_GRANT_TYPES.contains(grant)) {
                throw new BadRequestException("Unsupported grant type: " + grant);
            }
        }
        if (!grants.contains("authorization_code")) {
            throw new BadRequestException("The authorization_code grant is required.");
        }
        if (!grants.contains("refresh_token")) {
            throw new BadRequestException("The refresh_token grant is required.");
        }
        if (type == ApplicationType.PUBLIC_CLIENT && grants.contains("client_credentials")) {
            throw new BadRequestException("Public clients cannot use the client_credentials grant.");
        }
        return grants;
    }

    private static AuthorizationGrantType toGrantType(String value) {
        return switch (value) {
            case "authorization_code" -> AuthorizationGrantType.AUTHORIZATION_CODE;
            case "refresh_token" -> AuthorizationGrantType.REFRESH_TOKEN;
            case "client_credentials" -> AuthorizationGrantType.CLIENT_CREDENTIALS;
            default -> throw new BadRequestException("Unsupported grant type: " + value);
        };
    }

    private static int valueOrDefault(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record CreatedApplication(ApplicationResponse application, String clientSecret) {
    }
}
