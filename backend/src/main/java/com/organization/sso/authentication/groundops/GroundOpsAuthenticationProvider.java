package com.organization.sso.authentication.groundops;

import com.organization.sso.roles.UserRoleRepository;
import com.organization.sso.security.SsoUserPrincipal;
import com.organization.sso.users.AccountStatus;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import com.organization.sso.users.UserCredentialRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

@Component
public class GroundOpsAuthenticationProvider implements AuthenticationProvider {

    private static final Logger log = LoggerFactory.getLogger(GroundOpsAuthenticationProvider.class);

    private final ObjectProvider<GroundOpsIdentityProvider> identityProvider;
    private final GroundOpsUserProvisioningService provisioningService;
    private final SsoUserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final UserRoleRepository userRoleRepository;
    private final Clock clock;
    private final DaoAuthenticationProvider localProvider;

    public GroundOpsAuthenticationProvider(ObjectProvider<GroundOpsIdentityProvider> identityProvider,
                                           GroundOpsUserProvisioningService provisioningService,
                                           SsoUserRepository userRepository,
                                           UserCredentialRepository credentialRepository,
                                           UserRoleRepository userRoleRepository,
                                           UserDetailsService userDetailsService,
                                           PasswordEncoder passwordEncoder,
                                           Clock clock) {
        this.identityProvider = identityProvider;
        this.provisioningService = provisioningService;
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.userRoleRepository = userRoleRepository;
        this.clock = clock;
        this.localProvider = new DaoAuthenticationProvider(userDetailsService);
        this.localProvider.setPasswordEncoder(passwordEncoder);
        this.localProvider.setHideUserNotFoundExceptions(true);
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        GroundOpsIdentityProvider provider = identityProvider.getIfAvailable();
        log.debug("GroundOps identity provider configured: {}", provider != null);
        if (provider == null) {
            return localProvider.authenticate(authentication);
        }
        String username = authentication.getName();
        String password = authentication.getCredentials() == null
                ? null : authentication.getCredentials().toString();
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            return null;
        }

        GroundOpsIdentity identity;
        try {
            Optional<GroundOpsIdentity> found = provider.findByUsername(username);
            log.debug("GroundOps employee lookup found={}", found.isPresent());
            if (found.isEmpty()) {
                return localProvider.authenticate(authentication);
            }
            identity = found.get();
            log.debug("GroundOps employee active={} passwordFormat={}",
                    identity.active(), identity.passwordFormat());
        } catch (JdbcGroundOpsIdentityProvider.GroundOpsUnavailableException ex) {
            log.error("GroundOps identity lookup failed; failing authentication closed.");
            throw new AuthenticationServiceException("The GroundOps identity provider is unavailable.", ex);
        }

        Optional<SsoUser> existing = userRepository.findByUsernameIgnoreCase(username.trim());
        if (existing.isPresent()) {
            checkLocalLock(existing.get());
        }
        if (!identity.active()) {
            throw new DisabledException("Account is not available");
        }
        boolean passwordValid;
        try {
            passwordValid = provider.verifyPassword(identity, password);
        } catch (JdbcGroundOpsIdentityProvider.GroundOpsUnavailableException ex) {
            log.error("GroundOps password verification failed; failing authentication closed.");
            throw new AuthenticationServiceException("The GroundOps identity provider is unavailable.", ex);
        }
        log.debug("GroundOps password verification result: {}", passwordValid);
        if (!passwordValid) {
            throw new BadCredentialsException("Invalid credentials");
        }

        SsoUser user = provisioningService.provision(identity);
        log.debug("Provisioned local SSO user with status {}", user.getStatus());
        checkLocalLock(user);
        if (user.getStatus() == AccountStatus.SUSPENDED) {
            throw new DisabledException("Account is not available");
        }
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new DisabledException("Account is not available");
        }

        List<String> roleCodes = userRoleRepository.findRoleCodesByUserId(user.getId());
        SsoUserPrincipal principal = new SsoUserPrincipal(
                user.getId(),
                user.getUsername(),
                null,
                user.getDisplayName(),
                user.getEmail(),
                user.isEmailVerified(),
                user.getStatus(),
                false,
                false,
                false,
                false,
                user.isMfaEnabled(),
                new LinkedHashSet<>(roleCodes),
                null);
        UsernamePasswordAuthenticationToken result = UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities());
        result.setDetails(authentication.getDetails());
        return result;
    }

    private void checkLocalLock(SsoUser user) throws AuthenticationException {
        if (user.getStatus() == AccountStatus.LOCKED || user.isAccountLocked()) {
            throw new LockedException("Account is locked");
        }
        if (user.getStatus() == AccountStatus.SUSPENDED) {
            throw new DisabledException("Account is not available");
        }
        credentialRepository.findByUserId(user.getId())
                .filter(credential -> credential.isTemporarilyLocked(now()))
                .ifPresent(credential -> {
                    throw new LockedException("Account is temporarily locked");
                });
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
