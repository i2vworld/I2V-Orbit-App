package com.organization.sso.migration;

import com.organization.sso.common.PageResponse;
import com.organization.sso.common.Pagination;
import com.organization.sso.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;

@RestController
@RequestMapping("/api/v1/admin/migrations/groundops")
public class AdminMigrationController {

    private final GroundOpsMigrationService migrationService;
    private final MigrationRunRepository runRepository;
    private final CurrentUser currentUser;

    public AdminMigrationController(GroundOpsMigrationService migrationService,
                                    MigrationRunRepository runRepository,
                                    CurrentUser currentUser) {
        this.migrationService = migrationService;
        this.runRepository = runRepository;
        this.currentUser = currentUser;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SSO_MIGRATION_RUN')")
    public GroundOpsMigrationReport run(@RequestParam(defaultValue = "true") boolean dryRun,
                                        HttpServletRequest request) {
        return migrationService.migrate(dryRun, currentUser.actor(), request);
    }

    @GetMapping("/runs")
    @PreAuthorize("hasAuthority('SSO_MIGRATION_RUN')")
    public PageResponse<MigrationRunResponse> runs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        Pageable pageable = Pagination.pageable(page, size, 100, "startedAt");
        return PageResponse.from(runRepository.findAllByOrderByStartedAtDesc(pageable),
                this::toResponse);
    }

    private MigrationRunResponse toResponse(MigrationRun run) {
        return new MigrationRunResponse(run.getId(), run.getSourceSystem(), run.getStatus(),
                run.getStartedAt(), run.getCompletedAt(), run.getTotalRecords(), run.getMigrated(),
                run.getDuplicates(), run.getInactive(), run.getFailed(),
                run.getPasswordResetRequired(), run.getDetails());
    }

    public record MigrationRunResponse(java.util.UUID id, String sourceSystem, String status,
                                       OffsetDateTime startedAt, OffsetDateTime completedAt,
                                       int totalRecords, int migrated, int duplicates, int inactive,
                                       int failed, int passwordResetRequired, String details) {
    }
}
