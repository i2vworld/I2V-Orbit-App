package com.organization.sso.roles;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PermissionRepository extends JpaRepository<Permission, UUID> {

    Optional<Permission> findByPermissionCodeIgnoreCase(String permissionCode);

    List<Permission> findByPermissionCodeIn(List<String> permissionCodes);

    boolean existsByPermissionCodeIgnoreCase(String permissionCode);

    @Query("""
            select p from Permission p
            where (:query is null or :query = ''
                or lower(p.permissionCode) like lower(concat('%', :query, '%'))
                or lower(p.permissionName) like lower(concat('%', :query, '%')))
              and (:applicationId is null or p.applicationId = :applicationId)
            """)
    Page<Permission> search(@Param("query") String query,
                            @Param("applicationId") UUID applicationId,
                            Pageable pageable);

    @Query(value = """
            SELECT DISTINCT p.permission_code
            FROM sso_permissions p
            JOIN sso_role_permissions rp ON rp.permission_id = p.id
            JOIN sso_user_roles ur ON ur.role_id = rp.role_id
            WHERE ur.user_id = :userId
            """, nativeQuery = true)
    List<String> findPermissionCodesByUserId(@Param("userId") UUID userId);
}
