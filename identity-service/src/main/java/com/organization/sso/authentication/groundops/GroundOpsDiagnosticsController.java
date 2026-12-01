package com.organization.sso.authentication.groundops;

import com.organization.sso.exceptions.BadRequestException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/integrations/groundops")
public class GroundOpsDiagnosticsController {

    private final ObjectProvider<GroundOpsIdentityProvider> identityProvider;

    public GroundOpsDiagnosticsController(ObjectProvider<GroundOpsIdentityProvider> identityProvider) {
        this.identityProvider = identityProvider;
    }

    @GetMapping("/connectivity")
    @PreAuthorize("hasAuthority('SSO_MIGRATION_RUN')")
    public GroundOpsIdentityProvider.GroundOpsConnectivity connectivity() {
        GroundOpsIdentityProvider provider = identityProvider.getIfAvailable();
        if (provider == null) {
            throw new BadRequestException("GROUNDOPS_DISABLED",
                    "The GroundOps identity source is not configured.");
        }
        return provider.verifyConnectivity();
    }
}
