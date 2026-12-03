package com.organization.sso.migration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.organization.sso.audit.AuditService;
import com.organization.sso.config.SsoProperties;
import com.organization.sso.exceptions.BadRequestException;
import com.organization.sso.users.SsoUserRepository;
import com.organization.sso.users.UserCredentialRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class GroundOpsMigrationService {

    private static final String PROVIDER = "GROUNDOPS";
    private static final String SOURCE_SYSTEM = "GroundOps";

    private final SsoProperties properties;
    private final GroundOpsUserImporter importer;
    private final MigrationRunRepository runRepository;
    private final ExternalIdentityMappingRepository mappingRepository;
    private final SsoUserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final ObjectProvider<JdbcTemplate> groundOpsJdbcTemplate;

    public GroundOpsMigrationService(SsoProperties properties,
                                     GroundOpsUserImporter importer,
                                     MigrationRunRepository runRepository,
                                     ExternalIdentityMappingRepository mappingRepository,
                                     SsoUserRepository userRepository,
                                     UserCredentialRepository credentialRepository,
                                     AuditService auditService,
                                     ObjectMapper objectMapper,
                                     Clock clock,
                                     @Qualifier("groundOpsJdbcTemplate")
                                     ObjectProvider<JdbcTemplate> groundOpsJdbcTemplate) {
        this.properties = properties;
        this.importer = importer;
        this.runRepository = runRepository;
        this.mappingRepository = mappingRepository;
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.groundOpsJdbcTemplate = groundOpsJdbcTemplate;
    }

    public GroundOpsMigrationReport migrate(boolean dryRun, AuditService.Actor actor,
                                            HttpServletRequest request) {
        if (!properties.getGroundops().isEnabled()) {
            throw new BadRequestException("GROUNDOPS_MIGRATION_DISABLED",
                    "The GroundOps migration source is not enabled.");
        }
        String table = validateTable(properties.getGroundops().getEmployeeTable());
        JdbcTemplate jdbc = sourceJdbc();
        OffsetDateTime startedAt = now();
        List<GroundOpsEmployee> employees;
        try {
            employees = jdbc.query("""
                    SELECT _id AS ExternalId, UserName AS Username, FirstName, LastName, Mobile,
                           RoleName, IsActive, GreytHR,
                           L2Name, L3Name, L4Name, L5Name, DateOfJoining, DateOfResignOrBreak,
                           CASE WHEN Password IS NULL OR LTRIM(RTRIM(Password)) = '' THEN 0 ELSE 1 END AS HasPassword
                    FROM %s
                    """.formatted(table), (rs, rowNum) -> new GroundOpsEmployee(
                    rs.getString("ExternalId"),
                    rs.getString("Username"),
                    rs.getString("FirstName"),
                    rs.getString("LastName"),
                    rs.getString("Mobile"),
                    rs.getString("RoleName"),
                    rs.getString("IsActive"),
                    rs.getString("GreytHR"),
                    rs.getString("L2Name"),
                    rs.getString("L3Name"),
                    rs.getString("L4Name"),
                    rs.getString("L5Name"),
                    rs.getString("DateOfJoining"),
                    rs.getString("DateOfResignOrBreak"),
                    rs.getInt("HasPassword") == 1));
        } catch (RuntimeException ex) {
            throw new BadRequestException("GROUNDOPS_SOURCE_UNAVAILABLE",
                    "The GroundOps employee source could not be read.");
        }

        int total = employees.size();
        int migrated = 0;
        int linked = 0;
        int duplicates = 0;
        int inactive = 0;
        int failed = 0;
        int resetRequired = 0;
        List<String> failures = new ArrayList<>();

        for (GroundOpsEmployee employee : employees) {
            try {
                if (dryRun) {
                    DryRunResult result = dryRun(employee);
                    switch (result.kind()) {
                        case MIGRATED -> {
                            migrated++;
                            resetRequired++;
                        }
                        case LINKED -> {
                            linked++;
                            if (result.resetRequired()) {
                                resetRequired++;
                            }
                        }
                        case DUPLICATE -> duplicates++;
                    }
                    if (!employee.isActive()) {
                        inactive++;
                    }
                } else {
                    GroundOpsUserImporter.ImportResult result = importer.importOne(
                            employee,
                            properties.getGroundops().getRolePrefix(),
                            properties.getGroundops().getDefaultRole());
                    switch (result.outcome()) {
                        case "MIGRATED" -> migrated++;
                        case "LINKED" -> linked++;
                        case "DUPLICATE" -> duplicates++;
                        case "FAILED" -> {
                            failed++;
                            if (failures.size() < 50) {
                                failures.add(employee.username() + ": " + result.message());
                            }
                        }
                        default -> failed++;
                    }
                    if (result.passwordResetRequired()) {
                        resetRequired++;
                    }
                    if (!employee.isActive()) {
                        inactive++;
                    }
                }
            } catch (RuntimeException ex) {
                failed++;
                if (failures.size() < 50) {
                    failures.add(employee.username() + ": " + ex.getMessage());
                }
            }
        }

        OffsetDateTime completedAt = now();
        String status = failed == 0 ? "COMPLETED" : "COMPLETED_WITH_ERRORS";
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dryRun", dryRun);
        details.put("passwordMigration", "NOT_SUPPORTED_PLAINTEXT_SOURCE");
        details.put("passwordResetRequired", resetRequired);
        if (!failures.isEmpty()) {
            details.put("failures", failures);
        }

        MigrationRun run = new MigrationRun();
        run.setSourceSystem(SOURCE_SYSTEM);
        run.setStartedAt(startedAt);
        run.setCompletedAt(completedAt);
        run.setStatus(dryRun ? "DRY_RUN" : status);
        run.setTotalRecords(total);
        run.setMigrated(migrated);
        run.setDuplicates(duplicates);
        run.setInactive(inactive);
        run.setFailed(failed);
        run.setPasswordResetRequired(resetRequired);
        run.setDetails(writeDetails(details));
        run.setTriggeredBy(actor.userId());
        run = runRepository.save(run);

        Map<String, Object> auditDetails = new LinkedHashMap<>(details);
        auditDetails.put("total", total);
        auditDetails.put("migrated", migrated);
        auditDetails.put("linked", linked);
        auditDetails.put("duplicates", duplicates);
        auditDetails.put("failed", failed);
        auditService.requestSuccess(dryRun ? "GROUNDOPS_MIGRATION_DRY_RUN" : "GROUNDOPS_MIGRATION_RUN",
                "MIGRATION", run.getId().toString(), auditDetails, request);

        return new GroundOpsMigrationReport(
                run.getId(),
                SOURCE_SYSTEM,
                dryRun,
                run.getStatus(),
                total,
                migrated,
                linked,
                duplicates,
                inactive,
                failed,
                resetRequired,
                startedAt,
                completedAt,
                "Passwords are not migrated: the legacy GroundOps Password column is not a supported "
                        + "hash format. Every imported user must set a new password through the reset flow. "
                        + "GroundOps business data remains the source of truth.");
    }

    private DryRunResult dryRun(GroundOpsEmployee employee) {
        if (employee.externalId() == null || employee.externalId().isBlank()
                || employee.username() == null || employee.username().isBlank()) {
            return new DryRunResult(Kind.DUPLICATE, false);
        }
        if (mappingRepository.findByProviderAndExternalUserId(PROVIDER, employee.externalId()).isPresent()) {
            return new DryRunResult(Kind.DUPLICATE, false);
        }
        var existing = userRepository.findByUsernameIgnoreCase(employee.username().trim());
        if (existing.isPresent()) {
            boolean reset = !credentialRepository.findByUserId(existing.get().getId())
                    .map(com.organization.sso.users.UserCredential::hasPassword).orElse(false);
            return new DryRunResult(Kind.LINKED, reset);
        }
        return new DryRunResult(Kind.MIGRATED, true);
    }

    private JdbcTemplate sourceJdbc() {
        JdbcTemplate jdbcTemplate = groundOpsJdbcTemplate.getIfAvailable();
        if (jdbcTemplate == null) {
            throw new BadRequestException("GROUNDOPS_SOURCE_UNAVAILABLE",
                    "The GroundOps read-only database connection is not configured.");
        }
        return jdbcTemplate;
    }

    private static String validateTable(String configured) {
        String table = configured == null || configured.isBlank()
                ? "dbo.UserDetails" : configured.trim();
        if (!table.matches("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?$")) {
            throw new BadRequestException("Invalid GroundOps employee table configuration.");
        }
        String[] parts = table.split("\\.");
        if (parts.length == 1) {
            return "[" + parts[0] + "]";
        }
        return "[" + parts[0] + "].[" + parts[1] + "]";
    }

    private String writeDetails(Map<String, Object> details) {
        try {
            return objectMapper.writeValueAsString(details);
        } catch (Exception ex) {
            return null;
        }
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
    }

    private record DryRunResult(Kind kind, boolean resetRequired) {
    }

    private enum Kind {
        MIGRATED,
        LINKED,
        DUPLICATE
    }
}
