package com.organization.sso.migration;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExternalIdentityMappingRepository extends JpaRepository<ExternalIdentityMapping, UUID> {

    Optional<ExternalIdentityMapping> findByProviderAndExternalUserId(String provider, String externalUserId);

    Optional<ExternalIdentityMapping> findByUserIdAndProvider(UUID userId, String provider);

    List<ExternalIdentityMapping> findByProvider(String provider);

    long countByProvider(String provider);
}
