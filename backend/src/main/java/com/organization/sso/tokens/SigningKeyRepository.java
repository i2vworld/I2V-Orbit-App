package com.organization.sso.tokens;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SigningKeyRepository extends JpaRepository<SigningKeyMetadata, UUID> {

    Optional<SigningKeyMetadata> findByKeyId(String keyId);

    Optional<SigningKeyMetadata> findFirstByStatusOrderByCreatedAtDesc(SigningKeyStatus status);

    List<SigningKeyMetadata> findByStatusInOrderByCreatedAtAsc(List<SigningKeyStatus> statuses);

    List<SigningKeyMetadata> findByStatusOrderByCreatedAtDesc(SigningKeyStatus status);

    List<SigningKeyMetadata> findAllByOrderByCreatedAtDesc();
}
