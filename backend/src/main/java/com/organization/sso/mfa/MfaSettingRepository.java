package com.organization.sso.mfa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface MfaSettingRepository extends JpaRepository<MfaSetting, UUID> {

    Optional<MfaSetting> findByUserId(UUID userId);
}
