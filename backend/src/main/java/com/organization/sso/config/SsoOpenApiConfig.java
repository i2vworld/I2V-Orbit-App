package com.organization.sso.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exposes the embedded SSO control-plane APIs as a separate Swagger group.
 *
 * <p>The standard OIDC protocol endpoints (/oauth2/**, /.well-known/**,
 * /userinfo and /connect/logout) are implemented by Spring Authorization
 * Server filters rather than MVC controllers. They are documented in
 * docs/SSO_API.md and in the live discovery document.</p>
 */
@Configuration
public class SsoOpenApiConfig {

    @Bean
    public GroupedOpenApi ssoOpenApi() {
        return GroupedOpenApi.builder()
                .group("sso")
                .displayName("SSO / Identity API")
                .pathsToMatch("/api/v1/**")
                .build();
    }
}
