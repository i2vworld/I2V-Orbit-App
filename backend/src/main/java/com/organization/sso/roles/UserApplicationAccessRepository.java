package com.organization.sso.roles;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserApplicationAccessRepository extends JpaRepository<UserApplicationAccess, UUID> {

    Optional<UserApplicationAccess> findByUserIdAndApplicationId(UUID userId, UUID applicationId);

    List<UserApplicationAccess> findByUserIdAndStatus(UUID userId, GrantStatus status);

    Page<UserApplicationAccess> findByApplicationId(UUID applicationId, Pageable pageable);

    boolean existsByUserIdAndApplicationIdAndStatus(UUID userId, UUID applicationId, GrantStatus status);

    long countByApplicationIdAndStatus(UUID applicationId, GrantStatus status);
}
