package com.organization.sso.sessions;

import com.organization.sso.audit.AuditService;
import com.organization.sso.audit.LoginEventType;
import com.organization.sso.common.HashUtils;
import com.organization.sso.common.IpUtils;
import com.organization.sso.config.SsoProperties;
import com.organization.sso.security.SecurityPolicyService;
import com.organization.sso.security.SsoUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class SsoSessionService {

    public static final String SESSION_ATTRIBUTE = "SSO_SESSION_ID";
    public static final String MFA_PENDING_ATTRIBUTE = "SSO_MFA_PENDING";
    public static final String MFA_VERIFIED_ATTRIBUTE = "SSO_MFA_VERIFIED";
    public static final String MFA_SETUP_REQUIRED_ATTRIBUTE = "SSO_MFA_SETUP_REQUIRED";
    public static final String AUTHENTICATED_USER_ATTRIBUTE = "SSO_AUTHENTICATED_USER_ID";

    private final SsoSessionRepository repository;
    private final SsoProperties properties;
    private final SecurityPolicyService policyService;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;
    private final Clock clock;

    public SsoSessionService(SsoSessionRepository repository,
                             SsoProperties properties,
                             SecurityPolicyService policyService,
                             ApplicationEventPublisher eventPublisher,
                             AuditService auditService,
                             Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.policyService = policyService;
        this.eventPublisher = eventPublisher;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public SsoSession create(HttpServletRequest request, SsoUserPrincipal principal) {
        HttpSession httpSession = request.getSession(true);
        String sessionId = httpSession.getId();

        // Lock the current HTTP session ID before looking for its SSO row.
        // UPDLOCK/HOLDLOCK also blocks a second transaction trying to insert
        // the same new session ID, so the unique constraint is never raced.
        SsoSession existing = repository.findBySpringSessionIdForUpdate(sessionId).orElse(null);
        OffsetDateTime now = now();
        if (existing != null) {
            if (existing.isActive(now)
                    && existing.getUserId().equals(principal.getUserId())) {
                restoreSessionAttributes(httpSession, existing, principal);
                return existing;
            }

            // Keep the expired/revoked/other-user row intact. It owns the old
            // unique session ID, so move this authenticated HTTP session to a
            // fresh servlet session ID before inserting the replacement row.
            httpSession.removeAttribute(SESSION_ATTRIBUTE);
            sessionId = request.changeSessionId();
            HttpSession changedSession = request.getSession(false);
            if (changedSession == null || !sessionId.equals(changedSession.getId())) {
                throw new IllegalStateException("Could not rotate the SSO HTTP session ID.");
            }
            httpSession = changedSession;

            // Normally this is empty, but check the fresh ID in the same
            // transaction in case the servlet container reused it.
            existing = repository.findBySpringSessionIdForUpdate(sessionId).orElse(null);
            if (existing != null
                    && existing.isActive(now)
                    && existing.getUserId().equals(principal.getUserId())) {
                restoreSessionAttributes(httpSession, existing, principal);
                return existing;
            }
        }

        return createNewSession(request, httpSession, principal, now);
    }

    private SsoSession createNewSession(HttpServletRequest request,
                                        HttpSession httpSession,
                                        SsoUserPrincipal principal,
                                        OffsetDateTime now) {
        Duration idle = Duration.ofMinutes(Math.max(1, policyService.intValue(
                SecurityPolicyService.SESSION_IDLE_MINUTES,
                (int) properties.getSecurity().getSession().getIdleTimeout().toMinutes())));
        Duration absolute = Duration.ofMinutes(Math.max(5, policyService.intValue(
                SecurityPolicyService.SESSION_ABSOLUTE_MINUTES,
                (int) properties.getSecurity().getSession().getAbsoluteTimeout().toMinutes())));
        if (absolute.compareTo(idle) < 0) {
            absolute = idle;
        }

        SsoSession session = new SsoSession();
        session.setUserId(principal.getUserId());
        session.setSpringSessionId(httpSession.getId());
        session.setUserAgent(IpUtils.userAgent(request));
        String ip = IpUtils.clientIp(request);
        session.setIpHash(HashUtils.sha256Hex(ip));
        session.setIpMasked(IpUtils.mask(ip));
        session.setLastAccessedAt(now);
        session.setIdleExpiresAt(now.plus(idle));
        session.setExpiresAt(now.plus(absolute));
        session = repository.save(session);

        restoreSessionAttributes(httpSession, session, principal);
        httpSession.setMaxInactiveInterval((int) Math.min(Integer.MAX_VALUE, absolute.toSeconds()));
        return session;
    }

    private void restoreSessionAttributes(HttpSession httpSession,
                                          SsoSession session,
                                          SsoUserPrincipal principal) {
        httpSession.setAttribute(SESSION_ATTRIBUTE, session.getId().toString());
        httpSession.setAttribute(AUTHENTICATED_USER_ATTRIBUTE, principal.getUserId().toString());
    }

    @Transactional(readOnly = true)
    public Optional<SsoSession> findActive(UUID sessionId) {
        return repository.findById(sessionId).filter(session -> session.isActive(now()));
    }

    @Transactional(readOnly = true)
    public boolean isActive(UUID sessionId) {
        return repository.findById(sessionId)
                .map(session -> session.isActive(now()))
                .orElse(false);
    }

    @Transactional
    public Optional<SsoSession> touch(UUID sessionId) {
        Optional<SsoSession> found = repository.findById(sessionId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        SsoSession session = found.get();
        OffsetDateTime now = now();
        if (!session.isActive(now)) {
            if (session.getRevokedAt() == null) {
                revokeInternal(session, "EXPIRED", null, null, now);
            }
            return Optional.empty();
        }
        Duration touchInterval = properties.getSecurity().getSession().getTouchInterval();
        if (session.getLastAccessedAt().plus(touchInterval).isBefore(now)) {
            Duration idle = Duration.ofMinutes(Math.max(1, policyService.intValue(
                    SecurityPolicyService.SESSION_IDLE_MINUTES,
                    (int) properties.getSecurity().getSession().getIdleTimeout().toMinutes())));
            session.setLastAccessedAt(now);
            session.setIdleExpiresAt(min(now.plus(idle), session.getExpiresAt()));
            session = repository.save(session);
        }
        return Optional.of(session);
    }

    @Transactional
    public void revoke(UUID sessionId, String reason, UUID actorId, String actorUsername) {
        repository.findById(sessionId).ifPresent(session -> revokeInternal(session, reason, actorId, actorUsername, now()));
    }

    @Transactional
    public void revokeBySpringSessionId(String springSessionId, String reason,
                                        UUID actorId, String actorUsername) {
        if (springSessionId == null) {
            return;
        }
        repository.findBySpringSessionId(springSessionId)
                .filter(session -> session.getRevokedAt() == null)
                .ifPresent(session -> revokeInternal(session, reason, actorId, actorUsername, now()));
    }

    @Transactional
    public int revokeAllForUser(UUID userId, UUID exceptSessionId, String reason,
                                UUID actorId, String actorUsername) {
        List<SsoSession> active = repository.findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(userId);
        OffsetDateTime now = now();
        int revoked = 0;
        for (SsoSession session : active) {
            if (exceptSessionId != null && exceptSessionId.equals(session.getId())) {
                continue;
            }
            revokeInternal(session, reason, actorId, actorUsername, now);
            revoked++;
        }
        return revoked;
    }

    @Transactional(readOnly = true)
    public List<SsoSession> listActiveForUser(UUID userId) {
        return repository.findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(userId).stream()
                .filter(session -> session.isActive(now()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<SsoSession> listForUser(UUID userId, Pageable pageable) {
        return repository.findByUserId(userId, pageable);
    }

    @Transactional(readOnly = true)
    public Page<SsoSession> listActive(Pageable pageable) {
        return repository.findByRevokedAtIsNullAndExpiresAtAfter(now(), pageable);
    }

    @Transactional(readOnly = true)
    public Page<SsoSession> listAll(Pageable pageable) {
        return repository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public long activeCount() {
        return repository.countByRevokedAtIsNullAndExpiresAtAfter(now());
    }

    @Transactional
    public void revokeExpiredSessions() {
        OffsetDateTime now = now();
        for (SsoSession session : repository.findAll()) {
            if (session.getRevokedAt() == null
                    && (session.getExpiresAt().isBefore(now) || session.getIdleExpiresAt().isBefore(now))) {
                revokeInternal(session, "EXPIRED", null, null, now);
            }
        }
    }

    @Transactional
    public void recordLogout(UUID userId, String username, HttpServletRequest request) {
        auditService.login(LoginEventType.LOGOUT, userId, username, request, null);
    }

    private void revokeInternal(SsoSession session, String reason, UUID actorId,
                                String actorUsername, OffsetDateTime now) {
        if (session.getRevokedAt() != null) {
            return;
        }
        session.setRevokedAt(now);
        session.setRevokedReason(reason);
        repository.save(session);
        eventPublisher.publishEvent(new SsoSessionRevokedEvent(
                session.getId(), session.getUserId(), session.getSpringSessionId(),
                reason, actorId, actorUsername));
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
    }

    private static OffsetDateTime min(OffsetDateTime first, OffsetDateTime second) {
        return first.isBefore(second) ? first : second;
    }
}
