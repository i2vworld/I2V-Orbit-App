package com.organization.sso.password;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PasswordHistoryRepository extends JpaRepository<PasswordHistory, Long> {

    List<PasswordHistory> findTop20ByUserIdOrderByCreatedAtDesc(UUID userId);

    List<PasswordHistory> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
