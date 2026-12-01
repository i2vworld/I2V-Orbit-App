package com.organization.sso.security;

import com.organization.sso.config.SsoProperties;
import com.organization.sso.mfa.MfaSetting;
import com.organization.sso.mfa.MfaSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

@Service
public class MfaPolicyService {

    public enum Requirement {
        NONE,
        VERIFY,
        ENROLL
    }

    private static final Set<String> PRIVILEGED_ROLES = Set.of(
            "SUPER_ADMIN", "ORGANIZATION_ADMIN", "APPLICATION_ADMIN");

    private final MfaSettingRepository mfaSettingRepository;
    private final SecurityPolicyService policyService;
    private final SsoProperties properties;

    public MfaPolicyService(MfaSettingRepository mfaSettingRepository,
                            SecurityPolicyService policyService,
                            SsoProperties properties) {
        this.mfaSettingRepository = mfaSettingRepository;
        this.policyService = policyService;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public Requirement requirement(UUID userId, Set<String> roleCodes) {
        MfaSetting setting = mfaSettingRepository.findByUserId(userId).orElse(null);
        if (setting != null && setting.isMfaEnabled() && setting.isConfirmed()) {
            return Requirement.VERIFY;
        }
        boolean required = policyService.booleanValue(
                SecurityPolicyService.MFA_REQUIRED_FOR_PRIVILEGED,
                properties.getSecurity().getMfa().isRequiredForPrivileged());
        if (required && roleCodes != null && roleCodes.stream().anyMatch(PRIVILEGED_ROLES::contains)) {
            return Requirement.ENROLL;
        }
        return Requirement.NONE;
    }

    @Transactional(readOnly = true)
    public boolean isConfirmedEnabled(UUID userId) {
        return mfaSettingRepository.findByUserId(userId)
                .map(setting -> setting.isMfaEnabled() && setting.isConfirmed())
                .orElse(false);
    }
}
