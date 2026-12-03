package com.attendance.management.config;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Keeps the GroundOps and embedded SSO persistence units on the same
 * EntityManagerFactory/datasource while allowing MVC slice tests to avoid
 * loading JPA infrastructure.
 */
@Configuration
@EntityScan(basePackages = {"com.attendance.management.entity", "com.organization.sso"})
@EnableJpaRepositories(basePackages = {
        "com.attendance.management.repository",
        "com.organization.sso"
})
public class JpaConfig {
}
