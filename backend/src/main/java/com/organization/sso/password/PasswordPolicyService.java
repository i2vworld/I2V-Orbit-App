package com.organization.sso.password;

import com.organization.sso.config.SsoProperties;
import com.organization.sso.exceptions.BadRequestException;
import com.organization.sso.security.SecurityPolicyService;
import com.organization.sso.users.SsoUser;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class PasswordPolicyService {

    private static final Set<String> COMMON_PASSWORDS = Set.of(
            "password", "password1", "password123", "12345678", "123456789", "1234567890",
            "qwerty123", "qwertyuiop", "admin123", "welcome1", "letmein123", "changeme",
            "iloveyou", "dragon123", "monkey123", "football", "baseball", "sunshine1",
            "princess1", "abc12345", "passw0rd", "p@ssw0rd", "administrator");

    private final SsoProperties properties;
    private final SecurityPolicyService policyService;

    public PasswordPolicyService(SsoProperties properties, SecurityPolicyService policyService) {
        this.properties = properties;
        this.policyService = policyService;
    }

    public void validate(SsoUser user, String password) {
        List<String> violations = violations(user, password);
        if (!violations.isEmpty()) {
            throw new BadRequestException("WEAK_PASSWORD", String.join(" ", violations));
        }
    }

    public List<String> violations(SsoUser user, String password) {
        List<String> violations = new ArrayList<>();
        if (password == null || password.isEmpty()) {
            violations.add("Password is required.");
            return violations;
        }
        int minLength = Math.max(8, policyService.intValue(
                SecurityPolicyService.PASSWORD_MIN_LENGTH,
                properties.getSecurity().getPassword().getMinLength()));
        int maxLength = properties.getSecurity().getPassword().getMaxLength();
        if (password.length() < minLength) {
            violations.add("Password must be at least " + minLength + " characters long.");
        }
        if (password.length() > maxLength) {
            violations.add("Password must not exceed " + maxLength + " characters.");
        }
        if (properties.getSecurity().getPassword().isRequireUppercase()
                && !password.chars().anyMatch(Character::isUpperCase)) {
            violations.add("Password must contain an uppercase letter.");
        }
        if (properties.getSecurity().getPassword().isRequireLowercase()
                && !password.chars().anyMatch(Character::isLowerCase)) {
            violations.add("Password must contain a lowercase letter.");
        }
        if (properties.getSecurity().getPassword().isRequireDigit()
                && !password.chars().anyMatch(Character::isDigit)) {
            violations.add("Password must contain a digit.");
        }
        if (properties.getSecurity().getPassword().isRequireSpecial()
                && password.chars().noneMatch(ch -> !Character.isLetterOrDigit(ch) && !Character.isWhitespace(ch))) {
            violations.add("Password must contain a special character.");
        }
        if (password.chars().anyMatch(Character::isWhitespace)) {
            violations.add("Password must not contain whitespace.");
        }
        String normalized = password.toLowerCase(Locale.ROOT);
        if (COMMON_PASSWORDS.contains(normalized)) {
            violations.add("Password is too common.");
        }
        if (user != null) {
            String username = user.getUsername();
            if (username != null && username.length() >= 3
                    && normalized.contains(username.toLowerCase(Locale.ROOT))) {
                violations.add("Password must not contain the username.");
            }
            String email = user.getEmail();
            if (email != null && email.contains("@")) {
                String local = email.substring(0, email.indexOf('@'));
                if (local.length() >= 3 && normalized.contains(local.toLowerCase(Locale.ROOT))) {
                    violations.add("Password must not contain the email address.");
                }
            }
            String displayName = user.getDisplayName();
            if (displayName != null && displayName.length() >= 4
                    && normalized.contains(displayName.toLowerCase(Locale.ROOT))) {
                violations.add("Password must not contain the display name.");
            }
        }
        if (hasRepeatedRun(password, 4)) {
            violations.add("Password must not contain four or more repeated characters.");
        }
        return violations;
    }

    private static boolean hasRepeatedRun(String value, int runLength) {
        int run = 1;
        for (int i = 1; i < value.length(); i++) {
            if (value.charAt(i) == value.charAt(i - 1)) {
                run++;
                if (run >= runLength) {
                    return true;
                }
            } else {
                run = 1;
            }
        }
        return false;
    }
}
