package com.organization.sso.applications;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OAuthClientRepository extends JpaRepository<OAuthClient, UUID> {

    Optional<OAuthClient> findByClientId(String clientId);

    Optional<OAuthClient> findFirstByApplicationIdOrderByCreatedAtAsc(UUID applicationId);

    List<OAuthClient> findByApplicationId(UUID applicationId);

    boolean existsByClientId(String clientId);

    boolean existsByApplicationId(UUID applicationId);

    long countByApplicationId(UUID applicationId);
}
