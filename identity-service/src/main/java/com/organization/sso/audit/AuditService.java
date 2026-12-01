package com.organization.sso.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.organization.sso.common.HashUtils;
import com.organization.sso.common.IpUtils;
import com.organization.sso.common.JsonUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class AuditService {

    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "currentpassword", "newpassword", "token", "accesstoken", "refreshtoken",
            "idtoken", "secret", "clientsecret", "otp", "code", "recoverycode", "authorizationcode");

    private final AuditWriter writer;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public AuditService(AuditWriter writer, ObjectMapper objectMapper, Clock clock) {
        this.writer = writer;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public void success(String action, UUID actorId, String actorUsername, String entityType,
                        String entityId, String ipHash, Map<String, Object> details) {
        write(action, actorId, actorUsername, entityType, entityId, null, AuditOutcome.SUCCESS,
                ipHash, details);
    }

    public void failure(String action, UUID actorId, String actorUsername, String entityType,
                        String entityId, String ipHash, Map<String, Object> details) {
        write(action, actorId, actorUsername, entityType, entityId, null, AuditOutcome.FAILURE,
                ipHash, details);
    }

    public void application(String action, UUID actorId, String actorUsername, UUID applicationId,
                            String entityType, String entityId, Map<String, Object> details) {
        write(action, actorId, actorUsername, entityType, entityId, applicationId,
                AuditOutcome.SUCCESS, null, details);
    }

    public void requestSuccess(String action, String entityType, String entityId,
                               Map<String, Object> details, HttpServletRequest request) {
        Actor actor = currentActor();
        write(action, actor.userId(), actor.username(), entityType, entityId, null,
                AuditOutcome.SUCCESS, ipHash(request), details);
    }

    public void requestFailure(String action, String entityType, String entityId,
                               Map<String, Object> details, HttpServletRequest request) {
        Actor actor = currentActor();
        write(action, actor.userId(), actor.username(), entityType, entityId, null,
                AuditOutcome.FAILURE, ipHash(request), details);
    }

    public void login(LoginEventType eventType, UUID userId, String username,
                      HttpServletRequest request, String failureReason) {
        LoginHistory history = new LoginHistory();
        history.setUserId(userId);
        history.setUsernameAttempted(trim(username, 100));
        history.setEventType(eventType);
        history.setIpHash(ipHash(request));
        history.setIpMasked(request == null ? null : IpUtils.mask(IpUtils.clientIp(request)));
        history.setUserAgent(request == null ? null : IpUtils.userAgent(request));
        history.setFailureReason(trim(failureReason, 100));
        history.setCreatedAt(OffsetDateTime.now(clock.withZone(ZoneOffset.UTC)));
        writer.writeLogin(history);
    }

    public Actor currentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return new Actor(null, null);
        }
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            String subject = jwtAuthentication.getToken().getSubject();
            UUID userId = null;
            if (subject != null) {
                try {
                    userId = UUID.fromString(subject);
                } catch (IllegalArgumentException ignored) {
                    userId = null;
                }
            }
            String username = jwtAuthentication.getToken().getClaimAsString("preferred_username");
            return new Actor(userId, username == null ? authentication.getName() : username);
        }
        if (authentication.getPrincipal() instanceof com.organization.sso.security.SsoUserPrincipal principal) {
            return new Actor(principal.getUserId(), principal.getUsername());
        }
        return new Actor(null, authentication.getName());
    }

    private void write(String action, UUID actorId, String actorUsername, String entityType,
                       String entityId, UUID applicationId, AuditOutcome outcome, String ipHash,
                       Map<String, Object> details) {
        AuditLog log = new AuditLog();
        log.setActorUserId(actorId);
        log.setActorUsername(trim(actorUsername, 100));
        log.setAction(action);
        log.setEntityType(trim(entityType, 50));
        log.setEntityId(trim(entityId, 100));
        log.setApplicationId(applicationId);
        log.setOutcome(outcome);
        log.setDetails(JsonUtils.write(objectMapper, sanitize(details)));
        log.setIpHash(ipHash);
        log.setCreatedAt(OffsetDateTime.now(clock.withZone(ZoneOffset.UTC)));
        writer.writeAudit(log);
    }

    private Map<String, Object> sanitize(Map<String, Object> details) {
        if (details == null) {
            return null;
        }
        Map<String, Object> safe = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : details.entrySet()) {
            String key = entry.getKey() == null ? "" : entry.getKey().toLowerCase(Locale.ROOT)
                    .replace("_", "").replace("-", "");
            if (SENSITIVE_KEYS.stream().anyMatch(key::contains)) {
                safe.put(entry.getKey(), "[REDACTED]");
            } else {
                safe.put(entry.getKey(), entry.getValue());
            }
        }
        return safe;
    }

    private String ipHash(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        return HashUtils.sha256Hex(IpUtils.clientIp(request));
    }

    private static String trim(String value, int max) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() > max ? trimmed.substring(0, max) : trimmed;
    }

    public record Actor(UUID userId, String username) {
    }
}
