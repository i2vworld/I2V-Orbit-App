package com.organization.sso.applications;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "sso_client_redirect_uris")
public class ClientRedirectUri {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "oauth_client_id", nullable = false)
    private UUID oauthClientId;

    @Column(name = "uri", nullable = false, length = 2048)
    private String uri;

    @Column(name = "uri_hash", nullable = false, length = 64)
    private String uriHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "uri_type", nullable = false, length = 20)
    private RedirectUriType uriType;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now(ZoneOffset.UTC);

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getOauthClientId() {
        return oauthClientId;
    }

    public void setOauthClientId(UUID oauthClientId) {
        this.oauthClientId = oauthClientId;
    }

    public String getUri() {
        return uri;
    }

    public void setUri(String uri) {
        this.uri = uri;
    }

    public String getUriHash() {
        return uriHash;
    }

    public void setUriHash(String uriHash) {
        this.uriHash = uriHash;
    }

    public RedirectUriType getUriType() {
        return uriType;
    }

    public void setUriType(RedirectUriType uriType) {
        this.uriType = uriType;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
