package com.organization.sso.sessions;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SsoSessionRepository extends JpaRepository<SsoSession, UUID>, JpaSpecificationExecutor<SsoSession> {

    Optional<SsoSession> findBySpringSessionId(String springSessionId);

    /**
     * Serializes session creation for the same HTTP session ID inside the
     * current SQL transaction. The range lock also protects the "no row yet"
     * case, so two concurrent login completions cannot insert the same
     * spring_session_id.
     */
    @Query(value = """
            SELECT * FROM dbo.sso_sessions WITH (UPDLOCK, HOLDLOCK)
            WHERE spring_session_id = :springSessionId
            """, nativeQuery = true)
    Optional<SsoSession> findBySpringSessionIdForUpdate(
            @Param("springSessionId") String springSessionId);

    Optional<SsoSession> findBySpringSessionIdAndRevokedAtIsNull(String springSessionId);

    List<SsoSession> findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(UUID userId);

    Page<SsoSession> findByUserId(UUID userId, Pageable pageable);

    Page<SsoSession> findByRevokedAtIsNullAndExpiresAtAfter(OffsetDateTime now, Pageable pageable);

    long countByRevokedAtIsNullAndExpiresAtAfter(OffsetDateTime now);

    long countByUserIdAndRevokedAtIsNull(UUID userId);

    @Modifying
    @Query("""
            update SsoSession s set s.revokedAt = :now, s.revokedReason = :reason
            where s.userId = :userId and s.revokedAt is null
            """)
    int revokeAllForUser(@Param("userId") UUID userId,
                         @Param("now") OffsetDateTime now,
                         @Param("reason") String reason);

    @Modifying
    @Query("""
            update SsoSession s set s.revokedAt = :now, s.revokedReason = :reason
            where s.userId = :userId and s.revokedAt is null
              and (:exceptSessionId is null or s.id <> :exceptSessionId)
            """)
    int revokeAllForUserExcept(@Param("userId") UUID userId,
                               @Param("exceptSessionId") UUID exceptSessionId,
                               @Param("now") OffsetDateTime now,
                               @Param("reason") String reason);
}
