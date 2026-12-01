package com.organization.sso.security;

import com.organization.sso.audit.AuditService;
import com.organization.sso.audit.LoginEventType;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import com.organization.sso.users.UserCredential;
import com.organization.sso.users.UserCredentialRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@Service
public class LoginAttemptService {

    private final SsoUserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final SecurityPolicyService policyService;
    private final AuditService auditService;
    private final Clock clock;

    public LoginAttemptService(SsoUserRepository userRepository,
                               UserCredentialRepository credentialRepository,
                               SecurityPolicyService policyService,
                               AuditService auditService,
                               Clock clock) {
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.policyService = policyService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public void recordFailure(String username, HttpServletRequest request, String reason) {
        OffsetDateTime now = OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
        Optional<SsoUser> found = userRepository.findByUsernameIgnoreCase(
                username == null ? "" : username.trim());
        if (found.isEmpty()) {
            auditService.login(LoginEventType.LOGIN_FAILURE, null, username, request, reason);
            return;
        }
        SsoUser user = found.get();
        UserCredential credential = credentialRepository.findByUserId(user.getId()).orElse(null);
        if (credential == null) {
            auditService.login(LoginEventType.LOGIN_FAILURE, user.getId(), username, request, reason);
            return;
        }

        int attempts = credential.getFailedLoginAttempts() + 1;
        credential.setFailedLoginAttempts(attempts);
        credential.setLastFailedLoginAt(now);
        int maxAttempts = Math.max(3, policyService.intValue(
                SecurityPolicyService.PASSWORD_MAX_FAILED_ATTEMPTS, 5));
        if (attempts >= maxAttempts) {
            long lockoutMinutes = Math.max(1, policyService.intValue(
                    SecurityPolicyService.PASSWORD_LOCKOUT_MINUTES, 15));
            credential.setLockedUntil(now.plusMinutes(lockoutMinutes));
            auditService.login(LoginEventType.ACCOUNT_LOCKED, user.getId(), username, request,
                    "TEMPORARY_LOCKOUT");
        }
        credentialRepository.save(credential);
        auditService.login(LoginEventType.LOGIN_FAILURE, user.getId(), username, request, reason);
    }

    @Transactional
    public void recordSuccess(SsoUser user, HttpServletRequest request) {
        OffsetDateTime now = OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
        credentialRepository.findByUserId(user.getId()).ifPresent(credential -> {
            credential.setFailedLoginAttempts(0);
            credential.setLockedUntil(null);
            credential.setLastFailedLoginAt(null);
            credentialRepository.save(credential);
        });
        user.setLastLoginAt(now);
        userRepository.save(user);
        auditService.login(LoginEventType.LOGIN_SUCCESS, user.getId(), user.getUsername(), request, null);
    }

    @Transactional
    public void recordMfaFailure(String username, HttpServletRequest request) {
        auditService.login(LoginEventType.MFA_FAILURE, null, username, request, "INVALID_MFA_CODE");
    }
}
