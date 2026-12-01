package com.organization.sso.tokens;

import com.organization.sso.applications.ApplicationStatus;
import com.organization.sso.applications.OAuthClient;
import com.organization.sso.applications.OAuthClientRepository;
import com.organization.sso.audit.AuditService;
import com.organization.sso.config.SsoProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class BackChannelLogoutService {

    private static final Logger log = LoggerFactory.getLogger(BackChannelLogoutService.class);
    private static final String BACK_CHANNEL_EVENT = "http://schemas.openid.net/event/backchannel-logout";

    private final OAuthClientRepository clientRepository;
    private final JwtEncoder jwtEncoder;
    private final SigningKeyService signingKeyService;
    private final AuditService auditService;
    private final SsoProperties properties;
    private final RestClient restClient;
    private final Clock clock;

    public BackChannelLogoutService(OAuthClientRepository clientRepository,
                                    JwtEncoder jwtEncoder,
                                    SigningKeyService signingKeyService,
                                    AuditService auditService,
                                    SsoProperties properties,
                                    RestClient.Builder restClientBuilder,
                                    Clock clock) {
        this.clientRepository = clientRepository;
        this.jwtEncoder = jwtEncoder;
        this.signingKeyService = signingKeyService;
        this.auditService = auditService;
        this.properties = properties;
        this.restClient = restClientBuilder.build();
        this.clock = clock;
    }

    @Async("ssoTaskExecutor")
    public void notifyClients(UUID userId, UUID sessionId, List<String> clientIds) {
        if (userIdsMissing(userId, sessionId) || clientIds == null || clientIds.isEmpty()) {
            return;
        }
        for (String clientId : clientIds) {
            OAuthClient client = clientRepository.findByClientId(clientId).orElse(null);
            if (client == null || client.getStatus() != ApplicationStatus.ACTIVE
                    || client.getBackchannelLogoutUri() == null
                    || client.getBackchannelLogoutUri().isBlank()) {
                continue;
            }
            try {
                String logoutToken = createLogoutToken(userId, sessionId, clientId);
                MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
                form.add("logout_token", logoutToken);
                restClient.post()
                        .uri(client.getBackchannelLogoutUri())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(form)
                        .retrieve()
                        .toBodilessEntity();
                Map<String, Object> details = new LinkedHashMap<>();
                details.put("sessionId", sessionId);
                details.put("clientId", clientId);
                auditService.success("BACKCHANNEL_LOGOUT_SENT", null, "system",
                        "OAUTH_CLIENT", clientId, null, details);
            } catch (Exception ex) {
                log.warn("Back-channel logout failed for client {}: {}", clientId, ex.getMessage());
                Map<String, Object> details = new LinkedHashMap<>();
                details.put("sessionId", sessionId);
                details.put("clientId", clientId);
                details.put("error", ex.getClass().getSimpleName());
                auditService.failure("BACKCHANNEL_LOGOUT_FAILED", null, "system",
                        "OAUTH_CLIENT", clientId, null, details);
            }
        }
    }

    String createLogoutToken(UUID userId, UUID sessionId, String clientId) {
        OffsetDateTime now = OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
                .keyId(signingKeyService.activeKeyId())
                .type("JWT")
                .build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.getIssuer())
                .audience(List.of(clientId))
                .subject(userId.toString())
                .issuedAt(now.toInstant())
                .expiresAt(now.plus(Duration.ofMinutes(2)).toInstant())
                .id(UUID.randomUUID().toString())
                .claim("sid", sessionId.toString())
                .claim("events", Map.of(BACK_CHANNEL_EVENT, Map.of()))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static boolean userIdsMissing(UUID userId, UUID sessionId) {
        return userId == null || sessionId == null;
    }
}
