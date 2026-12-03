package com.organization.sso.security;

import com.organization.sso.audit.AuditService;
import com.organization.sso.config.SsoProperties;
import com.organization.sso.exceptions.BadRequestException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class SecurityPolicyService {

    public static final String PASSWORD_MIN_LENGTH = "password.min_length";
    public static final String PASSWORD_HISTORY_COUNT = "password.history_count";
    public static final String PASSWORD_MAX_FAILED_ATTEMPTS = "password.max_failed_attempts";
    public static final String PASSWORD_LOCKOUT_MINUTES = "password.lockout_duration_minutes";
    public static final String SESSION_IDLE_MINUTES = "session.idle_timeout_minutes";
    public static final String SESSION_ABSOLUTE_MINUTES = "session.absolute_timeout_minutes";
    public static final String MFA_REQUIRED_FOR_PRIVILEGED = "mfa.required_for_privileged";

    private static final Set<String> EDITABLE_KEYS = Set.of(
            PASSWORD_MIN_LENGTH,
            PASSWORD_HISTORY_COUNT,
            PASSWORD_MAX_FAILED_ATTEMPTS,
            PASSWORD_LOCKOUT_MINUTES,
            SESSION_IDLE_MINUTES,
            SESSION_ABSOLUTE_MINUTES,
            MFA_REQUIRED_FOR_PRIVILEGED);

    private final SecurityPolicyRepository repository;
    private final SsoProperties properties;
    private final AuditService auditService;
    private final Clock clock;

    public SecurityPolicyService(SecurityPolicyRepository repository,
                                 SsoProperties properties,
                                 AuditService auditService,
                                 Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Map<String, String> all() {
        Map<String, String> values = new LinkedHashMap<>();
        for (SecurityPolicy policy : repository.findAll()) {
            values.put(policy.getPolicyKey(), policy.getPolicyValue());
        }
        values.putIfAbsent(PASSWORD_MIN_LENGTH,
                String.valueOf(properties.getSecurity().getPassword().getMinLength()));
        values.putIfAbsent(PASSWORD_HISTORY_COUNT,
                String.valueOf(properties.getSecurity().getPassword().getHistoryCount()));
        values.putIfAbsent(PASSWORD_MAX_FAILED_ATTEMPTS,
                String.valueOf(properties.getSecurity().getPassword().getMaxFailedAttempts()));
        values.putIfAbsent(PASSWORD_LOCKOUT_MINUTES,
                String.valueOf(properties.getSecurity().getPassword().getLockoutDuration().toMinutes()));
        values.putIfAbsent(SESSION_IDLE_MINUTES,
                String.valueOf(properties.getSecurity().getSession().getIdleTimeout().toMinutes()));
        values.putIfAbsent(SESSION_ABSOLUTE_MINUTES,
                String.valueOf(properties.getSecurity().getSession().getAbsoluteTimeout().toMinutes()));
        values.putIfAbsent(MFA_REQUIRED_FOR_PRIVILEGED,
                String.valueOf(properties.getSecurity().getMfa().isRequiredForPrivileged()));
        return values;
    }

    @Transactional
    public Map<String, String> update(Map<String, String> requested, UUID actorId, String actorUsername) {
        if (requested == null || requested.isEmpty()) {
            throw new BadRequestException("No policy values were supplied.");
        }
        Map<String, String> before = all();
        for (Map.Entry<String, String> entry : requested.entrySet()) {
            String key = entry.getKey();
            if (!EDITABLE_KEYS.contains(key)) {
                throw new BadRequestException("Unknown security policy: " + key);
            }
            String normalized = validate(key, entry.getValue());
            SecurityPolicy policy = repository.findByPolicyKey(key).orElseGet(() -> {
                SecurityPolicy created = new SecurityPolicy();
                created.setPolicyKey(key);
                return created;
            });
            policy.setPolicyValue(normalized);
            policy.setUpdatedAt(OffsetDateTime.now(clock.withZone(ZoneOffset.UTC)));
            policy.setUpdatedBy(actorId);
            repository.save(policy);
        }
        Map<String, String> after = all();
        Map<String, Object> changes = new LinkedHashMap<>();
        changes.put("before", before);
        changes.put("after", after);
        auditService.success("SECURITY_POLICY_UPDATED", actorId, actorUsername, "SECURITY_POLICY",
                null, null, changes);
        return after;
    }

    public int intValue(String key, int fallback) {
        return repository.findByPolicyKey(key)
                .map(policy -> {
                    try {
                        return Integer.parseInt(policy.getPolicyValue().trim());
                    } catch (NumberFormatException ex) {
                        return fallback;
                    }
                })
                .orElse(fallback);
    }

    public boolean booleanValue(String key, boolean fallback) {
        return repository.findByPolicyKey(key)
                .map(policy -> Boolean.parseBoolean(policy.getPolicyValue().trim()))
                .orElse(fallback);
    }

    public List<String> editableKeys() {
        return EDITABLE_KEYS.stream().sorted().toList();
    }

    private String validate(String key, String value) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException("Policy value is required for " + key);
        }
        String trimmed = value.trim();
        if (MFA_REQUIRED_FOR_PRIVILEGED.equals(key)) {
            if (!"true".equalsIgnoreCase(trimmed) && !"false".equalsIgnoreCase(trimmed)) {
                throw new BadRequestException("Policy " + key + " must be true or false.");
            }
            return trimmed.toLowerCase();
        }
        try {
            int parsed = Integer.parseInt(trimmed);
            switch (key) {
                case PASSWORD_MIN_LENGTH -> {
                    if (parsed < 8 || parsed > 128) {
                        throw new BadRequestException("Minimum password length must be between 8 and 128.");
                    }
                }
                case PASSWORD_HISTORY_COUNT -> {
                    if (parsed < 0 || parsed > 50) {
                        throw new BadRequestException("Password history count must be between 0 and 50.");
                    }
                }
                case PASSWORD_MAX_FAILED_ATTEMPTS -> {
                    if (parsed < 3 || parsed > 50) {
                        throw new BadRequestException("Maximum failed attempts must be between 3 and 50.");
                    }
                }
                case PASSWORD_LOCKOUT_MINUTES -> {
                    if (parsed < 1 || parsed > 1440) {
                        throw new BadRequestException("Lockout duration must be between 1 and 1440 minutes.");
                    }
                }
                case SESSION_IDLE_MINUTES -> {
                    if (parsed < 1 || parsed > 1440) {
                        throw new BadRequestException("Idle timeout must be between 1 and 1440 minutes.");
                    }
                }
                case SESSION_ABSOLUTE_MINUTES -> {
                    if (parsed < 5 || parsed > 43200) {
                        throw new BadRequestException("Absolute timeout must be between 5 and 43200 minutes.");
                    }
                }
                default -> {
                    return trimmed;
                }
            }
            return Integer.toString(parsed);
        } catch (NumberFormatException ex) {
            throw new BadRequestException("Policy " + key + " must be a number.");
        }
    }
}
