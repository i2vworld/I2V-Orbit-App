package com.organization.sso.authentication.groundops;

import java.util.Optional;

public interface GroundOpsIdentityProvider {

    Optional<GroundOpsIdentity> findByUsername(String username);

    boolean verifyPassword(GroundOpsIdentity identity, String rawPassword);

    GroundOpsConnectivity verifyConnectivity();

    record GroundOpsConnectivity(
            boolean reachable,
            String databaseName,
            String loginName,
            String serverVersion,
            long employeeCount,
            boolean canReadEmployeeTable,
            boolean canWriteEmployeeTable,
            String message) {
    }
}
