package com.organization.sso.authentication.groundops;

import com.organization.sso.config.SsoProperties;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "GROUNDOPS_IT", matches = "true")
class GroundOpsAzureSqlServerIT {

    @Test
    void connectsToGroundOpsReadOnlyAndDiscoversEmployees() {
        String url = System.getenv().getOrDefault("GROUNDOPS_DB_URL",
                "jdbc:sqlserver://groundops.database.windows.net:1433;databaseName=farmer-db-for-ground-ops;encrypt=true;trustServerCertificate=false;loginTimeout=30");
        String username = System.getenv("GROUNDOPS_DB_USERNAME");
        String password = System.getenv("GROUNDOPS_DB_PASSWORD");
        assertThat(username).isNotBlank();
        assertThat(password).isNotBlank();

        HikariConfig config = new HikariConfig();
        config.setPoolName("groundops-it");
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        config.setReadOnly(true);
        config.setMaximumPoolSize(1);
        config.setInitializationFailTimeout(-1);
        try (HikariDataSource dataSource = new HikariDataSource(config)) {
            JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
            SsoProperties properties = new SsoProperties();
            properties.getGroundops().setEnabled(true);
            properties.getGroundops().setUrl(url);
            properties.getGroundops().setUsername(username);
            properties.getGroundops().setPassword(password);
            properties.getGroundops().setEmployeeTable("dbo.UserDetails");

            JdbcGroundOpsIdentityProvider provider =
                    new JdbcGroundOpsIdentityProvider(jdbcTemplate, properties);
            GroundOpsIdentityProvider.GroundOpsConnectivity connectivity = provider.verifyConnectivity();
            assertThat(connectivity.reachable()).isTrue();
            assertThat(connectivity.canReadEmployeeTable()).isTrue();
            assertThat(connectivity.employeeCount()).isGreaterThan(0);

            String employee = jdbcTemplate.queryForObject("""
                    SELECT TOP 1 UserName
                    FROM dbo.UserDetails
                    WHERE UserName IS NOT NULL AND LTRIM(RTRIM(UserName)) <> ''
                    ORDER BY _id
                    """, String.class);
            assertThat(employee).isNotBlank();
            assertThat(provider.findByUsername(employee)).isPresent();
        }
    }
}
