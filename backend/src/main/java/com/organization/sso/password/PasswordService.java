package com.organization.sso.password;

import com.organization.sso.audit.AuditService;
import com.organization.sso.audit.LoginEventType;
import com.organization.sso.common.HashUtils;
import com.organization.sso.config.SsoProperties;
import com.organization.sso.exceptions.BadRequestException;
import com.organization.sso.exceptions.NotFoundException;
import com.organization.sso.security.SecurityPolicyService;
import com.organization.sso.sessions.SsoSessionService;
import com.organization.sso.tokens.AuthorizationRevocationService;
import com.organization.sso.tokens.RefreshTokenService;
import com.organization.sso.users.AccountStatus;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import com.organization.sso.users.UserCredential;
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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PasswordService {

    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SPECIAL = "!@#$%^&*()-_=+[]{}";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SsoUserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final PasswordHistoryRepository passwordHistoryRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicyService policyService;
    private final SecurityPolicyService securityPolicyService;
    private final SsoSessionService sessionService;
    private final RefreshTokenService refreshTokenService;
    private final AuthorizationRevocationService authorizationRevocationService;
    private final PasswordResetMailer mailer;
    private final AuditService auditService;
    private final SsoProperties properties;
    private final Clock clock;

    public PasswordService(SsoUserRepository userRepository,
                           UserCredentialRepository credentialRepository,
                           PasswordHistoryRepository passwordHistoryRepository,
                           PasswordResetTokenRepository resetTokenRepository,
                           PasswordEncoder passwordEncoder,
                           PasswordPolicyService policyService,
                           SecurityPolicyService securityPolicyService,
                           SsoSessionService sessionService,
                           RefreshTokenService refreshTokenService,
                           AuthorizationRevocationService authorizationRevocationService,
                           PasswordResetMailer mailer,
                           AuditService auditService,
                           SsoProperties properties,
                           Clock clock) {
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.passwordHistoryRepository = passwordHistoryRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.policyService = policyService;
        this.securityPolicyService = securityPolicyService;
        this.sessionService = sessionService;
        this.refreshTokenService = refreshTokenService;
        this.authorizationRevocationService = authorizationRevocationService;
        this.mailer = mailer;
        this.auditService = auditService;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public void changePassword(UUID userId, String currentPassword, String newPassword,
                               String currentSessionId, HttpServletRequest request) {
        SsoUser user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found."));
        UserCredential credential = credentialRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("No password is configured for this account."));
        if (!credential.hasPassword()
                || currentPassword == null
                || !passwordEncoder.matches(currentPassword, credential.getPasswordHash())) {
            auditService.requestFailure("PASSWORD_CHANGE_FAILED", "USER", userId.toString(),
                    Map.of("reason", "INVALID_CURRENT_PASSWORD"), request);
            throw new BadRequestException("INVALID_CURRENT_PASSWORD", "The current password is incorrect.");
        }
        policyService.validate(user, newPassword);
        if (passwordEncoder.matches(newPassword, credential.getPasswordHash())) {
            throw new BadRequestException("PASSWORD_REUSED", "The new password must differ from the current password.");
        }
        ensureNotInHistory(userId, newPassword);

        updateCredential(user, credential, newPassword, false);
        invalidateResetTokens(userId);
        UUID currentSessionDbId = parseUuid(currentSessionId);
        int revoked = sessionService.revokeAllForUser(userId, currentSessionDbId,
                "PASSWORD_CHANGED", userId, user.getUsername());
        refreshTokenService.revokeForUser(userId);
        auditService.requestSuccess("PASSWORD_CHANGED", "USER", userId.toString(),
                Map.of("revokedSessions", revoked), request);
    }

    @Transactional
    public String adminResetPassword(UUID userId, UUID actorId, String actorUsername,
                                     HttpServletRequest request) {
        SsoUser user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found."));
        String temporaryPassword = generateTemporaryPassword(user);
        UserCredential credential = credentialRepository.findByUserId(userId)
                .orElseGet(() -> {
                    UserCredential created = new UserCredential();
                    created.setUserId(userId);
                    return created;
                });
        updateCredential(user, credential, temporaryPassword, true);
        if (user.getStatus() == AccountStatus.PENDING_ACTIVATION) {
            user.setStatus(AccountStatus.ACTIVE);
        }
        user.setAccountLocked(false);
        user.setPasswordResetRequired(false);
        userRepository.save(user);

        int revokedSessions = sessionService.revokeAllForUser(userId, null,
                "ADMIN_PASSWORD_RESET", actorId, actorUsername);
        List<String> authorizationIds = refreshTokenService.revokeForUser(userId);
        authorizationRevocationService.revokeIds(authorizationIds);
        invalidateResetTokens(userId);
        auditService.login(LoginEventType.PASSWORD_RESET, userId, user.getUsername(), request,
                "ADMIN_RESET");
        auditService.requestSuccess("ADMIN_PASSWORD_RESET", "USER", userId.toString(),
                Map.of("revokedSessions", revokedSessions), request);
        return temporaryPassword;
    }

    @Transactional
    public void requestPasswordReset(String usernameOrEmail, HttpServletRequest request) {
        if (usernameOrEmail == null || usernameOrEmail.isBlank()) {
            return;
        }
        String identifier = usernameOrEmail.trim();
        SsoUser user = userRepository.findByUsernameIgnoreCase(identifier)
                .or(() -> userRepository.findByEmailIgnoreCase(identifier))
                .orElse(null);
        if (user == null || user.getStatus() != AccountStatus.ACTIVE) {
            return;
        }
        UserCredential credential = credentialRepository.findByUserId(user.getId()).orElse(null);
        if (credential == null || !credential.hasPassword()) {
            return;
        }
        OffsetDateTime now = now();
        resetTokenRepository.invalidateActiveTokens(user.getId(), now);
        String token = HashUtils.randomToken(32);
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUserId(user.getId());
        resetToken.setTokenHash(HashUtils.sha256Hex(token));
        resetToken.setCreatedAt(now);
        resetToken.setExpiresAt(now.plus(properties.getSecurity().getPassword().getResetTokenTtl()));
        resetToken.setRequestedIpHash(request == null ? null
                : HashUtils.sha256Hex(com.organization.sso.common.IpUtils.clientIp(request)));
        resetTokenRepository.save(resetToken);
        boolean sent = mailer.send(user.getEmail(), user.getDisplayName(), token);
        auditService.requestSuccess("PASSWORD_RESET_REQUESTED", "USER", user.getId().toString(),
                Map.of("emailSent", sent), request);
    }

    @Transactional
    public void resetPassword(String token, String newPassword, HttpServletRequest request) {
        if (token == null || token.isBlank()) {
            throw new BadRequestException("INVALID_RESET_TOKEN", "The reset link is invalid or has expired.");
        }
        PasswordResetToken resetToken = resetTokenRepository
                .findByTokenHash(HashUtils.sha256Hex(token))
                .orElseThrow(() -> new BadRequestException(
                        "INVALID_RESET_TOKEN", "The reset link is invalid or has expired."));
        if (resetToken.getUsedAt() != null || resetToken.getExpiresAt().isBefore(now())) {
            throw new BadRequestException("INVALID_RESET_TOKEN", "The reset link is invalid or has expired.");
        }
        SsoUser user = userRepository.findById(resetToken.getUserId())
                .orElseThrow(() -> new BadRequestException(
                        "INVALID_RESET_TOKEN", "The reset link is invalid or has expired."));
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new BadRequestException("INVALID_RESET_TOKEN", "The reset link is invalid or has expired.");
        }
        UserCredential credential = credentialRepository.findByUserId(user.getId())
                .orElseThrow(() -> new BadRequestException(
                        "INVALID_RESET_TOKEN", "The reset link is invalid or has expired."));
        policyService.validate(user, newPassword);
        ensureNotInHistory(user.getId(), newPassword);
        updateCredential(user, credential, newPassword, false);
        resetToken.setUsedAt(now());
        resetTokenRepository.save(resetToken);
        invalidateResetTokens(user.getId());

        sessionService.revokeAllForUser(user.getId(), null, "PASSWORD_RESET", null, "system");
        List<String> authorizationIds = refreshTokenService.revokeForUser(user.getId());
        authorizationRevocationService.revokeIds(authorizationIds);
        auditService.login(LoginEventType.PASSWORD_RESET, user.getId(), user.getUsername(), request, null);
        auditService.requestSuccess("PASSWORD_RESET_COMPLETED", "USER", user.getId().toString(),
                Map.of(), request);
    }

    private void updateCredential(SsoUser user, UserCredential credential,
                                  String rawPassword, boolean mustChange) {
        OffsetDateTime now = now();
        credential.setPasswordHash(passwordEncoder.encode(rawPassword));
        credential.setPasswordAlgorithm("argon2id");
        credential.setPasswordChangedAt(now);
        credential.setFailedLoginAttempts(0);
        credential.setLockedUntil(null);
        credential.setLastFailedLoginAt(null);
        credential.setMustChangePassword(mustChange);
        credentialRepository.save(credential);

        PasswordHistory history = new PasswordHistory();
        history.setUserId(user.getId());
        history.setPasswordHash(credential.getPasswordHash());
        history.setCreatedAt(now);
        passwordHistoryRepository.save(history);
        user.setPasswordResetRequired(false);
        userRepository.save(user);
    }

    private void ensureNotInHistory(UUID userId, String rawPassword) {
        int historyCount = Math.max(0, securityPolicyService.intValue(
                SecurityPolicyService.PASSWORD_HISTORY_COUNT,
                properties.getSecurity().getPassword().getHistoryCount()));
        if (historyCount == 0) {
            return;
        }
        List<PasswordHistory> history = passwordHistoryRepository.findByUserIdOrderByCreatedAtDesc(userId);
        int checked = 0;
        for (PasswordHistory item : history) {
            if (checked++ >= historyCount) {
                break;
            }
            if (passwordEncoder.matches(rawPassword, item.getPasswordHash())) {
                throw new BadRequestException("PASSWORD_REUSED",
                        "The new password was used recently. Choose a different password.");
            }
        }
    }

    private void invalidateResetTokens(UUID userId) {
        resetTokenRepository.invalidateActiveTokens(userId, now());
    }

    private String generateTemporaryPassword(SsoUser user) {
        List<Character> characters = new ArrayList<>();
        characters.add(random(UPPER));
        characters.add(random(LOWER));
        characters.add(random(DIGITS));
        characters.add(random(SPECIAL));
        String all = UPPER + LOWER + DIGITS + SPECIAL;
        for (int i = 0; i < 12; i++) {
            characters.add(random(all));
        }
        String password;
        do {
            Collections.shuffle(characters, RANDOM);
            StringBuilder builder = new StringBuilder(characters.size());
            characters.forEach(builder::append);
            password = builder.toString();
        } while (!policyService.violations(user, password).isEmpty());
        return password;
    }

    private static char random(String alphabet) {
        return alphabet.charAt(RANDOM.nextInt(alphabet.length()));
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
    }

    private static UUID parseUuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
