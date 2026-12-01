package com.organization.sso.tokens;

import com.organization.sso.common.HashUtils;
import com.organization.sso.security.SsoUserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.Principal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

    private final RefreshTokenRepository repository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public RefreshTokenService(RefreshTokenRepository repository,
                               ApplicationEventPublisher eventPublisher,
                               Clock clock) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public void recordIssued(OAuth2Authorization authorization) {
        OAuth2Authorization.Token<?> refreshToken = authorization.getRefreshToken();
        if (refreshToken == null || refreshToken.getToken() == null) {
            return;
        }
        Subject subject = extractSubject(authorization);
        if (subject == null) {
            return;
        }
        String tokenValue = refreshToken.getToken().getTokenValue();
        String hash = HashUtils.sha256Hex(tokenValue);
        Optional<RefreshTokenRecord> latest = repository
                .findFirstByAuthorizationIdOrderByIssuedAtDesc(authorization.getId());
        if (latest.isPresent() && latest.get().getTokenHash().equals(hash)) {
            return;
        }

        UUID familyId = latest.map(RefreshTokenRecord::getTokenFamilyId).orElseGet(UUID::randomUUID);
        String parentHash = null;
        if (latest.isPresent()) {
            RefreshTokenRecord previous = latest.get();
            parentHash = previous.getTokenHash();
            if (previous.getStatus() == RefreshTokenStatus.ACTIVE) {
                previous.setStatus(RefreshTokenStatus.ROTATED);
                previous.setRotatedAt(now());
                repository.save(previous);
            }
        }

        RefreshTokenRecord record = new RefreshTokenRecord();
        record.setUserId(subject.userId());
        record.setSessionId(subject.sessionId());
        record.setAuthorizationId(authorization.getId());
        record.setClientId(authorization.getRegisteredClientId());
        record.setTokenHash(hash);
        record.setTokenFamilyId(familyId);
        record.setParentTokenHash(parentHash);
        record.setStatus(RefreshTokenStatus.ACTIVE);
        record.setIssuedAt(refreshToken.getToken().getIssuedAt() == null
                ? now() : refreshToken.getToken().getIssuedAt().atOffset(ZoneOffset.UTC));
        record.setExpiresAt(refreshToken.getToken().getExpiresAt() == null
                ? now().plusHours(8) : refreshToken.getToken().getExpiresAt().atOffset(ZoneOffset.UTC));
        repository.save(record);
    }

    @Transactional
    public boolean detectReuse(String tokenValue) {
        if (tokenValue == null || tokenValue.isBlank()) {
            return false;
        }
        Optional<RefreshTokenRecord> found = repository.findByTokenHash(HashUtils.sha256Hex(tokenValue));
        if (found.isEmpty()) {
            return false;
        }
        RefreshTokenRecord record = found.get();
        if (record.getStatus() == RefreshTokenStatus.EXPIRED) {
            return false;
        }
        if (record.getStatus() == RefreshTokenStatus.ROTATED
                || record.getStatus() == RefreshTokenStatus.REVOKED) {
            if (!record.isReuseDetected()) {
                record.setReuseDetected(true);
                record.setRevokedReason("REUSE_DETECTED");
                repository.save(record);
                eventPublisher.publishEvent(new RefreshTokenReuseDetectedEvent(
                        record.getUserId(), record.getSessionId(), record.getTokenFamilyId(),
                        record.getClientId()));
                log.warn("Refresh token reuse detected for user {} and client {}",
                        record.getUserId(), record.getClientId());
            }
            return true;
        }
        return false;
    }

    @Transactional
    public List<String> revokeForSession(UUID sessionId) {
        if (sessionId == null) {
            return List.of();
        }
        Set<String> authorizationIds = new LinkedHashSet<>();
        for (RefreshTokenRecord record : repository.findBySessionId(sessionId)) {
            authorizationIds.add(record.getAuthorizationId());
        }
        repository.revokeActiveForSession(sessionId, RefreshTokenStatus.ACTIVE,
                RefreshTokenStatus.REVOKED, now(), "SESSION_REVOKED");
        return new ArrayList<>(authorizationIds);
    }

    @Transactional
    public List<String> revokeForUser(UUID userId) {
        Set<String> authorizationIds = new LinkedHashSet<>();
        for (RefreshTokenRecord record : repository.findByUserIdAndStatus(userId, RefreshTokenStatus.ACTIVE)) {
            authorizationIds.add(record.getAuthorizationId());
        }
        for (RefreshTokenRecord record : repository.findByUserIdAndStatus(userId, RefreshTokenStatus.ROTATED)) {
            authorizationIds.add(record.getAuthorizationId());
        }
        repository.revokeActiveForUser(userId, RefreshTokenStatus.ACTIVE,
                RefreshTokenStatus.REVOKED, now(), "USER_REVOKED");
        return new ArrayList<>(authorizationIds);
    }

    @Transactional
    public List<String> revokeFamily(UUID familyId, String reason) {
        List<String> authorizationIds = repository.findByTokenFamilyId(familyId).stream()
                .map(RefreshTokenRecord::getAuthorizationId)
                .distinct()
                .toList();
        repository.revokeActiveFamily(familyId, RefreshTokenStatus.ACTIVE,
                RefreshTokenStatus.REVOKED, now(), reason);
        return authorizationIds;
    }

    @Transactional(readOnly = true)
    public List<String> clientIdsForSession(UUID sessionId) {
        return repository.findBySessionId(sessionId).stream()
                .map(RefreshTokenRecord::getClientId)
                .distinct()
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> authorizationIdsForFamily(UUID familyId) {
        return repository.findByTokenFamilyId(familyId).stream()
                .map(RefreshTokenRecord::getAuthorizationId)
                .distinct()
                .toList();
    }

    @Transactional
    public void markAuthorizationRevoked(String authorizationId) {
        for (RefreshTokenRecord record : repository.findByAuthorizationId(authorizationId)) {
            if (record.getStatus() == RefreshTokenStatus.ACTIVE) {
                record.setStatus(RefreshTokenStatus.REVOKED);
                record.setRevokedAt(now());
                record.setRevokedReason("AUTHORIZATION_REVOKED");
                repository.save(record);
            }
        }
    }

    @Transactional
    public void cleanupExpired() {
        OffsetDateTime now = now();
        for (RefreshTokenRecord record : repository.findAll()) {
            if (record.getStatus() == RefreshTokenStatus.ACTIVE && record.getExpiresAt().isBefore(now)) {
                record.setStatus(RefreshTokenStatus.EXPIRED);
                repository.save(record);
            }
        }
    }

    private Subject extractSubject(OAuth2Authorization authorization) {
        Object attribute = authorization.getAttribute(Principal.class.getName());
        Object principal = attribute;
        if (attribute instanceof Authentication authentication) {
            principal = authentication.getPrincipal();
        }
        if (principal instanceof SsoUserPrincipal ssoPrincipal) {
            UUID sessionId = null;
            if (ssoPrincipal.getSsoSessionId() != null) {
                try {
                    sessionId = UUID.fromString(ssoPrincipal.getSsoSessionId());
                } catch (IllegalArgumentException ignored) {
                    sessionId = null;
                }
            }
            return new Subject(ssoPrincipal.getUserId(), sessionId);
        }
        String composite = null;
        if (principal instanceof org.springframework.security.core.userdetails.UserDetails userDetails) {
            composite = userDetails.getUsername();
        } else if (principal instanceof String value) {
            composite = value;
        }
        if (composite != null && composite.contains("|")) {
            String[] parts = composite.split("\\|", 2);
            try {
                UUID userId = UUID.fromString(parts[0]);
                UUID sessionId = parts.length > 1 && !parts[1].isBlank()
                        ? UUID.fromString(parts[1]) : null;
                return new Subject(userId, sessionId);
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
        return null;
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
    }

    private record Subject(UUID userId, UUID sessionId) {
    }
}
