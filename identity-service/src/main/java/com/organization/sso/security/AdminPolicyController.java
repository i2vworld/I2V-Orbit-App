package com.organization.sso.security;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/security-policies")
public class AdminPolicyController {

    private final SecurityPolicyService policyService;
    private final CurrentUser currentUser;

    public AdminPolicyController(SecurityPolicyService policyService, CurrentUser currentUser) {
        this.policyService = policyService;
        this.currentUser = currentUser;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SSO_POLICY_VIEW')")
    public Map<String, String> get() {
        return policyService.all();
    }

    @PutMapping
    @PreAuthorize("hasAuthority('SSO_POLICY_UPDATE')")
    public Map<String, String> update(@RequestBody Map<String, String> values) {
        return policyService.update(values, currentUser.userId(), currentUser.username());
    }
}
