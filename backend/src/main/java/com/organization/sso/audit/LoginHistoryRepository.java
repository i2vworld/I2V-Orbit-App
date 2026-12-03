package com.organization.sso.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface LoginHistoryRepository extends JpaRepository<LoginHistory, Long>,
        JpaSpecificationExecutor<LoginHistory> {

    Page<LoginHistory> findByUserId(UUID userId, Pageable pageable);
}
