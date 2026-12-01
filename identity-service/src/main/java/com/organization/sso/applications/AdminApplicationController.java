package com.organization.sso.applications;

import com.organization.sso.applications.dto.ApplicationResponse;
import com.organization.sso.applications.dto.ApplicationStatusRequest;
import com.organization.sso.applications.dto.ClientSecretResponse;
import com.organization.sso.applications.dto.CreateApplicationRequest;
import com.organization.sso.applications.dto.UpdateApplicationRequest;
import com.organization.sso.applications.dto.UpdateRedirectUrisRequest;
import com.organization.sso.common.PageResponse;
import com.organization.sso.common.Pagination;
import com.organization.sso.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/applications")
public class AdminApplicationController {

    private final ApplicationService applicationService;
    private final CurrentUser currentUser;

    public AdminApplicationController(ApplicationService applicationService, CurrentUser currentUser) {
        this.applicationService = applicationService;
        this.currentUser = currentUser;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SSO_APPLICATION_CREATE')")
    public ResponseEntity<CreatedApplicationResponse> create(
            @Valid @RequestBody CreateApplicationRequest request) {
        ApplicationService.CreatedApplication created = applicationService.create(request,
                currentUser.actor());
        return ResponseEntity.status(HttpStatus.CREATED).body(new CreatedApplicationResponse(
                created.application(), created.clientSecret(),
                created.clientSecret() == null ? null
                        : "Store the client secret securely. It will not be returned again."));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SSO_APPLICATION_VIEW')")
    public PageResponse<ApplicationResponse> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return applicationService.list(query, status,
                Pagination.pageable(page, size, 200, "createdAt"));
    }

    @GetMapping("/{applicationId}")
    @PreAuthorize("hasAuthority('SSO_APPLICATION_VIEW')")
    public ApplicationResponse get(@PathVariable UUID applicationId) {
        return applicationService.get(applicationId);
    }

    @PutMapping("/{applicationId}")
    @PreAuthorize("hasAuthority('SSO_APPLICATION_UPDATE')")
    public ApplicationResponse update(@PathVariable UUID applicationId,
                                      @Valid @RequestBody UpdateApplicationRequest request) {
        return applicationService.update(applicationId, request, currentUser.actor());
    }

    @PutMapping("/{applicationId}/redirect-uris")
    @PreAuthorize("hasAuthority('SSO_APPLICATION_UPDATE')")
    public ApplicationResponse updateRedirectUris(
            @PathVariable UUID applicationId,
            @Valid @RequestBody UpdateRedirectUrisRequest request) {
        return applicationService.updateRedirectUris(applicationId, request, currentUser.actor());
    }

    @PatchMapping("/{applicationId}/status")
    @PreAuthorize("hasAuthority('SSO_APPLICATION_UPDATE')")
    public ApplicationResponse changeStatus(@PathVariable UUID applicationId,
                                            @Valid @RequestBody ApplicationStatusRequest request) {
        return applicationService.changeStatus(applicationId, request.status(), currentUser.actor());
    }

    @PostMapping("/{applicationId}/rotate-secret")
    @PreAuthorize("hasAuthority('SSO_APPLICATION_ROTATE_SECRET')")
    public ClientSecretResponse rotateSecret(@PathVariable UUID applicationId) {
        ApplicationResponse application = applicationService.get(applicationId);
        String secret = applicationService.rotateSecret(applicationId, currentUser.actor());
        return new ClientSecretResponse(application.clientId(), secret,
                "Store the client secret securely. It will not be returned again.");
    }

    public record CreatedApplicationResponse(ApplicationResponse application, String clientSecret,
                                             String warning) {
    }
}
