package com.organization.sso.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

@Configuration
public class DataSourceConfig {

    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource")
    public DataSourceProperties dataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean(name = "dataSource")
    @Primary
    @ConfigurationProperties("spring.datasource.hikari")
    public HikariDataSource dataSource(DataSourceProperties dataSourceProperties) {
        return dataSourceProperties.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
    }

    @Bean(name = "jdbcTemplate")
    @Primary
    public JdbcTemplate jdbcTemplate(@Qualifier("dataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean(name = "groundOpsDataSource")
    @ConditionalOnExpression("'${app.groundops.enabled:true}' == 'true' and '${app.groundops.url:}' != '' and '${app.groundops.username:}' != ''")
    public HikariDataSource groundOpsDataSource(SsoProperties properties) {
        SsoProperties.GroundOps groundOps = properties.getGroundops();
        HikariConfig config = new HikariConfig();
        config.setPoolName("groundops-identity-readonly");
        config.setJdbcUrl(groundOps.getUrl());
        config.setUsername(groundOps.getUsername());
        config.setPassword(groundOps.getPassword());
        config.setDriverClassName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
        config.setReadOnly(true);
        config.setAutoCommit(true);
        config.setMaximumPoolSize(3);
        config.setMinimumIdle(0);
        config.setConnectionTimeout(15000);
        config.setValidationTimeout(5000);
        config.setConnectionTestQuery("SELECT 1");
        config.setInitializationFailTimeout(-1);
        return new HikariDataSource(config);
    }

    @Bean(name = "groundOpsJdbcTemplate")
    @ConditionalOnExpression("'${app.groundops.enabled:true}' == 'true' and '${app.groundops.url:}' != '' and '${app.groundops.username:}' != ''")
    public JdbcTemplate groundOpsJdbcTemplate(
            @Qualifier("groundOpsDataSource") DataSource groundOpsDataSource) {
        JdbcTemplate template = new JdbcTemplate(groundOpsDataSource);
        template.setQueryTimeout(30);
        return template;
    }
}
