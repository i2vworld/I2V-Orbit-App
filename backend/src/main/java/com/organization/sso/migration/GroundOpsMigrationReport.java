package com.organization.sso.migration;

import java.time.OffsetDateTime;
import java.util.UUID;

public record GroundOpsMigrationReport(
        UUID runId,
        String sourceSystem,
        boolean dryRun,
        String status,
        int totalEmployees,
        int migratedUsers,
        int linkedExistingUsers,
        int duplicateUsers,
        int inactiveUsers,
        int failedMigrations,
        int usersRequiringPasswordReset,
        OffsetDateTime startedAt,
        OffsetDateTime completedAt,
        String notes) {
}
