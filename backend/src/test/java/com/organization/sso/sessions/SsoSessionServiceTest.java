package com.organization.sso.sessions;

import com.organization.sso.audit.AuditService;
import com.organization.sso.config.SsoProperties;
import com.organization.sso.security.SecurityPolicyService;
import com.organization.sso.security.SsoUserPrincipal;
import com.organization.sso.users.AccountStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SsoSessionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-04T08:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();

    @Test
    void createsSessionWhenNoDatabaseRowExists() {
        Fixture fixture = new Fixture();

        SsoSession created = fixture.service.create(fixture.request.request, fixture.principal);

        assertThat(created.getSpringSessionId()).isEqualTo("session-1");
        assertThat(created.getUserId()).isEqualTo(USER_ID);
        assertThat(fixture.request.sessionAttributes)
                .containsEntry(SsoSessionService.SESSION_ATTRIBUTE, created.getId().toString())
                .containsEntry(SsoSessionService.AUTHENTICATED_USER_ATTRIBUTE, USER_ID.toString());
        verify(fixture.repository).save(any(SsoSession.class));
    }

    @Test
    void reusesActiveRowWhenSessionAttributeWasLost() {
        Fixture fixture = new Fixture();
        SsoSession active = activeSession(USER_ID, "session-1");
        when(fixture.repository.findBySpringSessionIdForUpdate("session-1"))
                .thenReturn(Optional.of(active));

        SsoSession result = fixture.service.create(fixture.request.request, fixture.principal);

        assertThat(result).isSameAs(active);
        assertThat(fixture.request.sessionAttributes)
                .containsEntry(SsoSessionService.SESSION_ATTRIBUTE, active.getId().toString());
        verify(fixture.repository, never()).save(any(SsoSession.class));
    }

    @Test
    void rotatesHttpSessionAndKeepsExpiredRowIntact() {
        Fixture fixture = new Fixture();
        SsoSession expired = activeSession(USER_ID, "session-1");
        expired.setIdleExpiresAt(OffsetDateTime.of(2026, 12, 4, 7, 0, 0, 0, ZoneOffset.UTC));
        expired.setExpiresAt(OffsetDateTime.of(2026, 12, 4, 7, 0, 0, 0, ZoneOffset.UTC));
        when(fixture.repository.findBySpringSessionIdForUpdate("session-1"))
                .thenReturn(Optional.of(expired));
        when(fixture.repository.findBySpringSessionIdForUpdate("session-1-rotated"))
                .thenReturn(Optional.empty());

        SsoSession result = fixture.service.create(fixture.request.request, fixture.principal);

        assertThat(fixture.request.currentSessionId).isEqualTo("session-1-rotated");
        assertThat(result.getSpringSessionId()).isEqualTo("session-1-rotated");
        assertThat(result.getId()).isNotEqualTo(expired.getId());
        assertThat(expired.getRevokedAt()).isNull();
        assertThat(fixture.request.sessionAttributes)
                .containsEntry(SsoSessionService.SESSION_ATTRIBUTE, result.getId().toString());
    }

    @Test
    void rotatesHttpSessionWhenExistingRowBelongsToAnotherUser() {
        Fixture fixture = new Fixture();
        SsoSession otherUser = activeSession(UUID.randomUUID(), "session-1");
        when(fixture.repository.findBySpringSessionIdForUpdate("session-1"))
                .thenReturn(Optional.of(otherUser));
        when(fixture.repository.findBySpringSessionIdForUpdate("session-1-rotated"))
                .thenReturn(Optional.empty());

        SsoSession result = fixture.service.create(fixture.request.request, fixture.principal);

        assertThat(result.getUserId()).isEqualTo(USER_ID);
        assertThat(result.getSpringSessionId()).isEqualTo("session-1-rotated");
        assertThat(otherUser.getUserId()).isNotEqualTo(USER_ID);
        assertThat(fixture.request.currentSessionId).isEqualTo("session-1-rotated");
    }

    @Test
    void serializesConcurrentCreationsForTheSameHttpSession() throws Exception {
        SsoSessionRepository sharedRepository = mock(SsoSessionRepository.class);
        Fixture first = new Fixture(sharedRepository);
        Fixture second = new Fixture(sharedRepository);
        AtomicReference<SsoSession> stored = new AtomicReference<>();
        ReentrantLock databaseRangeLock = new ReentrantLock();
        AtomicInteger saves = new AtomicInteger();
        when(sharedRepository.findBySpringSessionIdForUpdate("session-1")).thenAnswer(invocation -> {
            databaseRangeLock.lock();
            SsoSession existing = stored.get();
            if (existing == null) {
                // Simulate the SQL range lock being held until save/commit.
                return Optional.empty();
            }
            databaseRangeLock.unlock();
            return Optional.of(existing);
        });
        when(sharedRepository.save(any(SsoSession.class))).thenAnswer(invocation -> {
            SsoSession saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            stored.set(saved);
            saves.incrementAndGet();
            databaseRangeLock.unlock();
            return saved;
        });

        // Both calls use the same database lock and save mock, but separate
        // HTTP session objects with the same servlet session ID.

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<SsoSession> firstResult = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return first.service.create(first.request.request, first.principal);
            });
            Future<SsoSession> secondResult = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return second.service.create(second.request.request, second.principal);
            });
            start.countDown();

            SsoSession one = firstResult.get(10, TimeUnit.SECONDS);
            SsoSession two = secondResult.get(10, TimeUnit.SECONDS);

            assertThat(one.getId()).isEqualTo(two.getId());
            assertThat(saves).hasValue(1);
        } finally {
            executor.shutdownNow();
        }
    }

    private static SsoSession activeSession(UUID userId, String springSessionId) {
        SsoSession session = new SsoSession();
        session.setId(UUID.randomUUID());
        session.setUserId(userId);
        session.setSpringSessionId(springSessionId);
        session.setLastAccessedAt(OffsetDateTime.of(2026, 12, 4, 8, 0, 0, 0, ZoneOffset.UTC));
        session.setIdleExpiresAt(OffsetDateTime.of(2026, 12, 4, 9, 0, 0, 0, ZoneOffset.UTC));
        session.setExpiresAt(OffsetDateTime.of(2026, 12, 4, 9, 0, 0, 0, ZoneOffset.UTC));
        return session;
    }

    private static final class Fixture {
        private final SsoSessionRepository repository;
        private final SsoUserPrincipal principal = new SsoUserPrincipal(
                USER_ID, "I00387", null, "Test User", null, false,
                AccountStatus.ACTIVE, false, false, false, false, false,
                Set.of("GROUNDOPS_HEAD_OFFICE"), null);
        private final SsoSessionService service;
        private final TestHttpRequest request = new TestHttpRequest("session-1");

        private Fixture() {
            this(mock(SsoSessionRepository.class));
        }

        private Fixture(SsoSessionRepository repository) {
            this.repository = repository;
            SsoProperties properties = new SsoProperties();
            SecurityPolicyService policyService = mock(SecurityPolicyService.class);
            when(policyService.intValue(anyString(), anyInt()))
                    .thenAnswer(invocation -> invocation.getArgument(1));
            service = new SsoSessionService(repository, properties, policyService,
                    mock(ApplicationEventPublisher.class), mock(AuditService.class),
                    Clock.fixed(NOW, ZoneOffset.UTC));
            when(repository.findBySpringSessionIdForUpdate("session-1"))
                    .thenReturn(Optional.empty());
            when(repository.findBySpringSessionIdForUpdate("session-1-rotated"))
                    .thenReturn(Optional.empty());
            when(repository.save(any(SsoSession.class))).thenAnswer(invocation -> {
                SsoSession saved = invocation.getArgument(0);
                saved.setId(UUID.randomUUID());
                return saved;
            });
        }
    }

    private static final class TestHttpRequest {
        private final HttpServletRequest request = mock(HttpServletRequest.class);
        private final HttpSession session = mock(HttpSession.class);
        private final Map<String, Object> sessionAttributes = new HashMap<>();
        private String currentSessionId;

        private TestHttpRequest(String initialSessionId) {
            currentSessionId = initialSessionId;
            when(request.getSession(true)).thenReturn(session);
            when(request.getSession(false)).thenReturn(session);
            when(request.getRemoteAddr()).thenReturn("127.0.0.1");
            when(request.getHeader("User-Agent")).thenReturn("SsoSessionServiceTest");
            when(request.changeSessionId()).thenAnswer(invocation -> {
                currentSessionId = currentSessionId + "-rotated";
                return currentSessionId;
            });
            when(session.getId()).thenAnswer(invocation -> currentSessionId);
            when(session.getAttribute(anyString()))
                    .thenAnswer(invocation -> sessionAttributes.get(invocation.getArgument(0)));
            doAnswer(invocation -> {
                sessionAttributes.put(invocation.getArgument(0), invocation.getArgument(1));
                return null;
            }).when(session).setAttribute(anyString(), any());
            doAnswer(invocation -> {
                sessionAttributes.remove(invocation.getArgument(0));
                return null;
            }).when(session).removeAttribute(anyString());
        }
    }
}

