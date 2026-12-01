package com.organization.sso.tokens;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/signing-keys")
public class AdminSigningKeyController {

    private final SigningKeyService signingKeyService;

    public AdminSigningKeyController(SigningKeyService signingKeyService) {
        this.signingKeyService = signingKeyService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SSO_SIGNING_KEY_VIEW')")
    public List<Map<String, Object>> list() {
        return signingKeyService.listMetadata();
    }

    @PostMapping("/rotate")
    @PreAuthorize("hasAuthority('SSO_SIGNING_KEY_ROTATE')")
    public Map<String, String> rotate() {
        return Map.of("activeKeyId", signingKeyService.rotate());
    }
}
