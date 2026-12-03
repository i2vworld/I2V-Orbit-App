package com.organization.sso.applications.dto;

public record ClientSecretResponse(String clientId, String clientSecret, String warning) {
}
