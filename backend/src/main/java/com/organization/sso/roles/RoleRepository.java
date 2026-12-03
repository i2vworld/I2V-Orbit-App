package com.organization.sso.roles;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends JpaRepository<Role, UUID> {

    Optional<Role> findByRoleCodeIgnoreCase(String roleCode);

    boolean existsByRoleCodeIgnoreCase(String roleCode);

    List<Role> findByRoleType(RoleType roleType);

    List<Role> findByApplicationId(UUID applicationId);

    List<Role> findBySystemRoleTrue();

    @Query("""
            select r from Role r
            where (:query is null or :query = ''
                or lower(r.roleCode) like lower(concat('%', :query, '%'))
                or lower(r.roleName) like lower(concat('%', :query, '%')))
              and (:roleType is null or r.roleType = :roleType)
              and (:applicationId is null or r.applicationId = :applicationId)
            """)
    Page<Role> search(@Param("query") String query,
                      @Param("roleType") RoleType roleType,
                      @Param("applicationId") UUID applicationId,
                      Pageable pageable);
}
