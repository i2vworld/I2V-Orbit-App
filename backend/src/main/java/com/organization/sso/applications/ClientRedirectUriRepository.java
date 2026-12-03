package com.organization.sso.applications;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ClientRedirectUriRepository extends JpaRepository<ClientRedirectUri, UUID> {

    List<ClientRedirectUri> findByOauthClientIdAndUriTypeOrderByCreatedAtAsc(
            UUID oauthClientId, RedirectUriType uriType);

    List<ClientRedirectUri> findByOauthClientId(UUID oauthClientId);

    @Modifying
    @Query("delete from ClientRedirectUri r where r.oauthClientId = :oauthClientId and r.uriType = :uriType")
    void deleteByOauthClientIdAndUriType(@Param("oauthClientId") UUID oauthClientId,
                                         @Param("uriType") RedirectUriType uriType);
}
