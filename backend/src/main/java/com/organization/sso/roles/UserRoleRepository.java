package com.organization.sso.roles;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {

    List<UserRole> findByUserId(UUID userId);

    List<UserRole> findByRoleId(UUID roleId);

    Optional<UserRole> findByUserIdAndRoleId(UUID userId, UUID roleId);

    boolean existsByUserIdAndRoleId(UUID userId, UUID roleId);

    long countByUserId(UUID userId);

    @Modifying
    void deleteByUserIdAndRoleId(UUID userId, UUID roleId);

    @Query(value = """
            SELECT DISTINCT r.role_code
            FROM sso_roles r
            JOIN sso_user_roles ur ON ur.role_id = r.id
            WHERE ur.user_id = :userId
            """, nativeQuery = true)
    List<String> findRoleCodesByUserId(@Param("userId") UUID userId);

    @Query(value = """
            SELECT DISTINCT r.role_code
            FROM sso_roles r
            JOIN sso_user_roles ur ON ur.role_id = r.id
            WHERE ur.user_id = :userId
              AND (r.application_id = :applicationId OR ur.application_id = :applicationId)
            """, nativeQuery = true)
    List<String> findRoleCodesByUserIdAndApplication(@Param("userId") UUID userId,
                                                     @Param("applicationId") UUID applicationId);
}
