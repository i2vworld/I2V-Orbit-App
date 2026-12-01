package com.organization.sso.users;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SsoUserRepository extends JpaRepository<SsoUser, UUID> {

    Optional<SsoUser> findByUsernameIgnoreCase(String username);

    Optional<SsoUser> findByEmailIgnoreCase(String email);

    Optional<SsoUser> findByEmployeeCodeIgnoreCase(String employeeCode);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmployeeCodeIgnoreCase(String employeeCode);

    long countByStatus(AccountStatus status);

    @Query("""
            select u from SsoUser u
            where (:query is null or :query = ''
                or lower(u.username) like lower(concat('%', :query, '%'))
                or lower(u.displayName) like lower(concat('%', :query, '%'))
                or lower(u.email) like lower(concat('%', :query, '%'))
                or lower(u.employeeCode) like lower(concat('%', :query, '%'))
                or lower(u.firstName) like lower(concat('%', :query, '%'))
                or lower(u.lastName) like lower(concat('%', :query, '%')))
              and (:status is null or u.status = :status)
            """)
    Page<SsoUser> search(@Param("query") String query,
                         @Param("status") AccountStatus status,
                         Pageable pageable);
}
