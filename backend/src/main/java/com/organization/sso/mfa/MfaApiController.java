package com.organization.sso.mfa;

import com.organization.sso.mfa.dto.MfaCodeRequest;
import com.organization.sso.mfa.dto.MfaDisableRequest;
import com.organization.sso.mfa.dto.MfaPasswordRequest;
import com.organization.sso.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/auth/mfa")
public class MfaApiController {

    private final MfaService mfaService;
    private final CurrentUser currentUser;

    public MfaApiController(MfaService mfaService, CurrentUser currentUser) {
        this.mfaService = mfaService;
        this.currentUser = currentUser;
    }

    @GetMapping
    public MfaService.MfaStatus status() {
        return mfaService.status(currentUser.userId());
    }

    @PostMapping("/totp/enroll")
    public MfaService.Enrollment enroll(HttpServletRequest request) {
        return mfaService.startEnrollment(currentUser.userId(), request);
    }

    @PostMapping("/totp/confirm")
    public RecoveryCodesResponse confirm(@Valid @RequestBody MfaCodeRequest body,
                                         HttpServletRequest request) {
        List<String> codes = mfaService.confirmEnrollment(currentUser.userId(), body.code(), request);
        return new RecoveryCodesResponse(codes,
                "Store these recovery codes securely. They will not be shown again.");
    }

    @PostMapping("/disable")
    public ResponseEntity<Void> disable(@Valid @RequestBody MfaDisableRequest body,
                                        HttpServletRequest request) {
        mfaService.disable(currentUser.userId(), body.code(), body.password(), request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/recovery-codes/regenerate")
    public RecoveryCodesResponse regenerate(@Valid @RequestBody MfaPasswordRequest body,
                                            HttpServletRequest request) {
        List<String> codes = mfaService.regenerateRecoveryCodes(currentUser.userId(),
                body.password(), request);
        return new RecoveryCodesResponse(codes,
                "Store these recovery codes securely. Previous codes are no longer valid.");
    }

    public record RecoveryCodesResponse(List<String> recoveryCodes, String warning) {
    }
}
