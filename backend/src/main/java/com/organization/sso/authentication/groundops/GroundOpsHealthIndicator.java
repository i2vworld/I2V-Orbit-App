package com.organization.sso.authentication.groundops;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;

public class GroundOpsHealthIndicator implements HealthIndicator {

    private final GroundOpsIdentityProvider identityProvider;

    public GroundOpsHealthIndicator(GroundOpsIdentityProvider identityProvider) {
        this.identityProvider = identityProvider;
    }

    @Override
    public Health health() {
        GroundOpsIdentityProvider.GroundOpsConnectivity connectivity =
                identityProvider.verifyConnectivity();
        if (!connectivity.reachable()) {
            return Health.down()
                    .withDetail("database", "GroundOps employee database")
                    .withDetail("message", connectivity.message())
                    .build();
        }
        return Health.up()
                .withDetail("database", connectivity.databaseName())
                .withDetail("employeeCount", connectivity.employeeCount())
                .withDetail("readOnly", !connectivity.canWriteEmployeeTable())
                .build();
    }
}
