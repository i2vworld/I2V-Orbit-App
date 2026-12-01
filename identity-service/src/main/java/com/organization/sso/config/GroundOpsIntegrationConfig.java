package com.organization.sso.config;

import com.organization.sso.authentication.groundops.GroundOpsHealthIndicator;
import com.organization.sso.authentication.groundops.GroundOpsIdentityProvider;
import com.organization.sso.authentication.groundops.JdbcGroundOpsIdentityProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class GroundOpsIntegrationConfig {

    @Bean
    @ConditionalOnExpression("'${app.groundops.enabled:true}' == 'true' and '${app.groundops.url:}' != '' and '${app.groundops.username:}' != ''")
    public GroundOpsIdentityProvider groundOpsIdentityProvider(
            @Qualifier("groundOpsJdbcTemplate") JdbcTemplate groundOpsJdbcTemplate,
            SsoProperties properties) {
        return new JdbcGroundOpsIdentityProvider(groundOpsJdbcTemplate, properties);
    }

    @Bean
    @ConditionalOnExpression("'${app.groundops.enabled:true}' == 'true' and '${app.groundops.url:}' != '' and '${app.groundops.username:}' != ''")
    public HealthIndicator groundOpsHealthIndicator(GroundOpsIdentityProvider identityProvider) {
        return new GroundOpsHealthIndicator(identityProvider);
    }
}
