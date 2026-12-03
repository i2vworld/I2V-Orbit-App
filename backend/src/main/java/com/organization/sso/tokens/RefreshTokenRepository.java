package com.organization.sso.tokens;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshTokenRecord, UUID> {

    Optional<RefreshTokenRecord> findByTokenHash(String tokenHash);

    Optional<RefreshTokenRecord> findFirstByAuthorizationIdOrderByIssuedAtDesc(String authorizationId);

    List<RefreshTokenRecord> findByTokenFamilyId(UUID tokenFamilyId);

    List<RefreshTokenRecord> findBySessionId(UUID sessionId);

    List<RefreshTokenRecord> findByAuthorizationId(String authorizationId);

    List<RefreshTokenRecord> findByUserIdAndStatus(UUID userId, RefreshTokenStatus status);

    @Modifying
    @Query("""
            update RefreshTokenRecord t set t.status = :revoked, t.revokedAt = :now, t.revokedReason = :reason
            where t.sessionId = :sessionId and t.status = :active
            """)
    int revokeActiveForSession(@Param("sessionId") UUID sessionId,
                               @Param("active") RefreshTokenStatus active,
                               @Param("revoked") RefreshTokenStatus revoked,
                               @Param("now") OffsetDateTime now,
                               @Param("reason") String reason);

    @Modifying
    @Query("""
            update RefreshTokenRecord t set t.status = :revoked, t.revokedAt = :now, t.revokedReason = :reason
            where t.tokenFamilyId = :familyId and t.status = :active
            """)
    int revokeActiveFamily(@Param("familyId") UUID familyId,
                           @Param("active") RefreshTokenStatus active,
                           @Param("revoked") RefreshTokenStatus revoked,
                           @Param("now") OffsetDateTime now,
                           @Param("reason") String reason);

    @Modifying
    @Query("""
            update RefreshTokenRecord t set t.status = :revoked, t.revokedAt = :now, t.revokedReason = :reason
            where t.userId = :userId and t.status = :active
            """)
    int revokeActiveForUser(@Param("userId") UUID userId,
                            @Param("active") RefreshTokenStatus active,
                            @Param("revoked") RefreshTokenStatus revoked,
                            @Param("now") OffsetDateTime now,
                            @Param("reason") String reason);
}
