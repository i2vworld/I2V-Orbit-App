package com.organization.sso.applications;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SsoApplicationRepository extends JpaRepository<SsoApplication, UUID> {

    Optional<SsoApplication> findByApplicationCodeIgnoreCase(String applicationCode);

    boolean existsByApplicationCodeIgnoreCase(String applicationCode);

    Page<SsoApplication> findByStatus(ApplicationStatus status, Pageable pageable);

    @Query("""
            select a from SsoApplication a
            where (:query is null or :query = ''
                or lower(a.applicationName) like lower(concat('%', :query, '%'))
                or lower(a.applicationCode) like lower(concat('%', :query, '%')))
              and (:status is null or a.status = :status)
            """)
    Page<SsoApplication> search(@Param("query") String query,
                                @Param("status") ApplicationStatus status,
                                Pageable pageable);
}
