package com.organization.sso.security;

import com.organization.sso.config.SsoProperties;
import com.organization.sso.roles.UserRoleRepository;
import com.organization.sso.users.AccountStatus;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import com.organization.sso.users.UserCredential;
import com.organization.sso.users.UserCredentialRepository;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.List;

@Service
public class SsoUserDetailsService implements UserDetailsService {

    private final SsoUserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final UserRoleRepository userRoleRepository;
    private final SsoProperties properties;
    private final Clock clock;

    public SsoUserDetailsService(SsoUserRepository userRepository,
                                 UserCredentialRepository credentialRepository,
                                 UserRoleRepository userRoleRepository,
                                 SsoProperties properties,
                                 Clock clock) {
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.userRoleRepository = userRoleRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        if (username == null || username.isBlank()) {
            throw new UsernameNotFoundException("Invalid credentials");
        }
        SsoUser user = userRepository.findByUsernameIgnoreCase(username.trim())
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
        return buildPrincipal(user, true);
    }

    @Transactional(readOnly = true)
    public SsoUserPrincipal loadByUserId(java.util.UUID userId) {
        SsoUser user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
        return buildPrincipal(user, false);
    }

    private SsoUserPrincipal buildPrincipal(SsoUser user, boolean requirePassword) {
        UserCredential credential = credentialRepository.findByUserId(user.getId())
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));

        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new DisabledException("Account is not available");
        }
        OffsetDateTime now = OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
        if (user.isAccountLocked() || credential.isTemporarilyLocked(now)) {
            throw new LockedException("Account is locked");
        }
        if (requirePassword && !credential.hasPassword()) {
            throw new DisabledException("Account requires activation");
        }

        boolean credentialExpired = false;
        int expirationDays = properties.getSecurity().getPassword().getExpirationDays();
        if (expirationDays > 0 && credential.getPasswordChangedAt() != null) {
            credentialExpired = credential.getPasswordChangedAt().plusDays(expirationDays).isBefore(now);
        }

        List<String> roleCodes = userRoleRepository.findRoleCodesByUserId(user.getId());
        return new SsoUserPrincipal(
                user.getId(),
                user.getUsername(),
                credential.getPasswordHash(),
                user.getDisplayName(),
                user.getEmail(),
                user.isEmailVerified(),
                user.getStatus(),
                user.isAccountLocked(),
                credential.isTemporarilyLocked(now),
                credentialExpired,
                credential.isMustChangePassword() || user.isPasswordResetRequired(),
                user.isMfaEnabled(),
                new LinkedHashSet<>(roleCodes),
                null);
    }
}
