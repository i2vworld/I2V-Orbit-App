package com.organization.sso.migration;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface MigrationRunRepository extends JpaRepository<MigrationRun, UUID> {

    Page<MigrationRun> findAllByOrderByStartedAtDesc(Pageable pageable);
}
