package com.organization.sso.mfa;

import com.organization.sso.audit.AuditService;
import com.organization.sso.audit.LoginEventType;
import com.organization.sso.users.UserCredential;
import com.organization.sso.common.HashUtils;
import com.organization.sso.config.SsoProperties;
import com.organization.sso.exceptions.BadRequestException;
import com.organization.sso.exceptions.NotFoundException;
import com.organization.sso.security.SecretCipher;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import com.organization.sso.users.UserCredentialRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class MfaService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int MAX_FAILED_ATTEMPTS = 5;

    private final MfaSettingRepository settingRepository;
    private final MfaRecoveryCodeRepository recoveryCodeRepository;
    private final SsoUserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final SecretCipher secretCipher;
    private final TotpService totpService;
    private final PasswordEncoder passwordEncoder;
    private final SsoProperties properties;
    private final AuditService auditService;
    private final Clock clock;

    public MfaService(MfaSettingRepository settingRepository,
                      MfaRecoveryCodeRepository recoveryCodeRepository,
                      SsoUserRepository userRepository,
                      UserCredentialRepository credentialRepository,
                      SecretCipher secretCipher,
                      TotpService totpService,
                      PasswordEncoder passwordEncoder,
                      SsoProperties properties,
                      AuditService auditService,
                      Clock clock) {
        this.settingRepository = settingRepository;
        this.recoveryCodeRepository = recoveryCodeRepository;
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.secretCipher = secretCipher;
        this.totpService = totpService;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public Enrollment startEnrollment(UUID userId, HttpServletRequest request) {
        SsoUser user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found."));
        MfaSetting setting = settingRepository.findByUserId(userId).orElseGet(() -> {
            MfaSetting created = new MfaSetting();
            created.setUserId(userId);
            return created;
        });
        if (setting.isMfaEnabled() && setting.isConfirmed()) {
            throw new BadRequestException("MFA is already enabled for this account.");
        }
        String secret;
        OffsetDateTime now = now();
        if (setting.getTotpSecretEncrypted() != null
                && setting.getSecretCreatedAt() != null
                && setting.getSecretCreatedAt().plusMinutes(10).isAfter(now)) {
            secret = secretCipher.decrypt(setting.getTotpSecretEncrypted());
        } else {
            secret = totpService.generateSecret();
            setting.setTotpSecretEncrypted(secretCipher.encrypt(secret));
            setting.setSecretCreatedAt(now);
        }
        setting.setMfaType(MfaType.TOTP);
        setting.setConfirmedAt(null);
        setting.setMfaEnabled(false);
        setting.setFailedAttempts(0);
        setting.setLockedUntil(null);
        settingRepository.save(setting);
        auditService.requestSuccess("MFA_ENROLLMENT_STARTED", "USER", userId.toString(),
                Map.of(), request);
        return new Enrollment(secret, totpService.otpauthUri(user.getUsername(), secret));
    }

    @Transactional
    public List<String> confirmEnrollment(UUID userId, String code, HttpServletRequest request) {
        MfaSetting setting = settingRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("Start MFA enrollment before confirming it."));
        if (setting.isMfaEnabled() && setting.isConfirmed()) {
            throw new BadRequestException("MFA is already enabled for this account.");
        }
        String secret = secretCipher.decrypt(setting.getTotpSecretEncrypted());
        if (!totpService.verify(secret, code)) {
            auditService.requestFailure("MFA_ENROLLMENT_FAILED", "USER", userId.toString(),
                    Map.of("reason", "INVALID_CODE"), request);
            throw new BadRequestException("INVALID_MFA_CODE", "The verification code is invalid.");
        }
        OffsetDateTime now = now();
        setting.setConfirmedAt(now);
        setting.setMfaEnabled(true);
        setting.setFailedAttempts(0);
        setting.setLockedUntil(null);
        settingRepository.save(setting);
        SsoUser user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found."));
        user.setMfaEnabled(true);
        userRepository.save(user);
        List<String> recoveryCodes = regenerateRecoveryCodesInternal(userId);
        auditService.login(LoginEventType.MFA_ENROLLED, userId, user.getUsername(), request, null);
        auditService.requestSuccess("MFA_ENROLLED", "USER", userId.toString(), Map.of(), request);
        return recoveryCodes;
    }

    @Transactional
    public void disable(UUID userId, String code, String password, HttpServletRequest request) {
        SsoUser user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found."));
        if (password == null || !passwordVerifies(user, password)) {
            throw new BadRequestException("INVALID_PASSWORD", "The current password is incorrect.");
        }
        MfaSetting setting = settingRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("MFA is not enabled for this account."));
        if (!verifyInternal(userId, setting, code)) {
            throw new BadRequestException("INVALID_MFA_CODE", "The verification code is invalid.");
        }
        setting.setMfaEnabled(false);
        setting.setConfirmedAt(null);
        setting.setTotpSecretEncrypted(null);
        settingRepository.save(setting);
        recoveryCodeRepository.deleteAllForUser(userId);
        user.setMfaEnabled(false);
        userRepository.save(user);
        auditService.requestSuccess("MFA_DISABLED", "USER", userId.toString(), Map.of(), request);
    }

    @Transactional
    public VerificationResult verify(UUID userId, String code, HttpServletRequest request) {
        MfaSetting setting = settingRepository.findByUserId(userId).orElse(null);
        if (setting == null || !setting.isMfaEnabled() || !setting.isConfirmed()) {
            return VerificationResult.NOT_ENROLLED;
        }
        OffsetDateTime now = now();
        if (setting.getLockedUntil() != null && setting.getLockedUntil().isAfter(now)) {
            return VerificationResult.LOCKED;
        }
        if (verifyInternal(userId, setting, code)) {
            setting.setFailedAttempts(0);
            setting.setLockedUntil(null);
            settingRepository.save(setting);
            auditService.login(LoginEventType.MFA_SUCCESS, userId, null, request, null);
            return VerificationResult.SUCCESS;
        }
        int failed = setting.getFailedAttempts() + 1;
        setting.setFailedAttempts(failed);
        if (failed >= MAX_FAILED_ATTEMPTS) {
            setting.setLockedUntil(now.plusMinutes(15));
            setting.setFailedAttempts(0);
        }
        settingRepository.save(setting);
        auditService.login(LoginEventType.MFA_FAILURE, userId, null, request, "INVALID_CODE");
        return setting.getLockedUntil() != null && setting.getLockedUntil().isAfter(now)
                ? VerificationResult.LOCKED : VerificationResult.INVALID;
    }

    @Transactional
    public List<String> regenerateRecoveryCodes(UUID userId, String password,
                                                HttpServletRequest request) {
        SsoUser user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found."));
        if (!passwordVerifies(user, password)) {
            throw new BadRequestException("INVALID_PASSWORD", "The current password is incorrect.");
        }
        MfaSetting setting = settingRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("MFA is not enabled for this account."));
        if (!setting.isMfaEnabled() || !setting.isConfirmed()) {
            throw new BadRequestException("MFA is not enabled for this account.");
        }
        List<String> codes = regenerateRecoveryCodesInternal(userId);
        auditService.requestSuccess("MFA_RECOVERY_CODES_REGENERATED", "USER", userId.toString(),
                Map.of("count", codes.size()), request);
        return codes;
    }

    @Transactional(readOnly = true)
    public MfaStatus status(UUID userId) {
        MfaSetting setting = settingRepository.findByUserId(userId).orElse(null);
        boolean enabled = setting != null && setting.isMfaEnabled() && setting.isConfirmed();
        OffsetDateTime now = now();
        boolean locked = setting != null && setting.getLockedUntil() != null
                && setting.getLockedUntil().isAfter(now);
        long remaining = recoveryCodeRepository.countByUserIdAndUsedAtIsNull(userId);
        return new MfaStatus(enabled, locked, remaining,
                setting == null ? null : setting.getConfirmedAt());
    }

    private boolean verifyInternal(UUID userId, MfaSetting setting, String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        String secret = secretCipher.decrypt(setting.getTotpSecretEncrypted());
        if (totpService.verify(secret, code)) {
            return true;
        }
        String normalized = code.toUpperCase(java.util.Locale.ROOT)
                .replace("-", "").replace(" ", "");
        List<MfaRecoveryCode> candidates = recoveryCodeRepository.findByUserIdAndUsedAtIsNull(userId);
        for (MfaRecoveryCode candidate : candidates) {
            if (HashUtils.constantTimeEquals(candidate.getCodeHash(),
                    HashUtils.sha256Hex(normalized))) {
                candidate.setUsedAt(now());
                recoveryCodeRepository.save(candidate);
                return true;
            }
        }
        return false;
    }

    private boolean passwordVerifies(SsoUser user, String password) {
        if (password == null) {
            return false;
        }
        UserCredential credential = credentialRepository.findByUserId(user.getId()).orElse(null);
        return credential != null && credential.hasPassword()
                && passwordEncoder.matches(password, credential.getPasswordHash());
    }

    private List<String> regenerateRecoveryCodesInternal(UUID userId) {
        recoveryCodeRepository.deleteAllForUser(userId);
        int count = Math.max(5, properties.getSecurity().getMfa().getRecoveryCodeCount());
        List<String> plainCodes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String code = randomRecoveryCode();
            plainCodes.add(code);
            MfaRecoveryCode entity = new MfaRecoveryCode();
            entity.setUserId(userId);
            entity.setCodeHash(HashUtils.sha256Hex(code.replace("-", "")));
            entity.setCreatedAt(now());
            recoveryCodeRepository.save(entity);
        }
        return plainCodes;
    }

    private static String randomRecoveryCode() {
        StringBuilder builder = new StringBuilder(10);
        for (int i = 0; i < 10; i++) {
            if (i == 5) {
                builder.append('-');
            }
            builder.append(RECOVERY_ALPHABET.charAt(RANDOM.nextInt(RECOVERY_ALPHABET.length())));
        }
        return builder.toString();
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
    }

    public enum VerificationResult {
        SUCCESS,
        INVALID,
        LOCKED,
        NOT_ENROLLED
    }

    public record Enrollment(String secret, String otpauthUri) {
    }

    public record MfaStatus(boolean enabled, boolean locked, long remainingRecoveryCodes,
                            OffsetDateTime confirmedAt) {
    }
}

