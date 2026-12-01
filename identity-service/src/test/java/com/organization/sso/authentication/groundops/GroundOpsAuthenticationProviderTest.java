package com.organization.sso.authentication.groundops;

import com.organization.sso.roles.UserRoleRepository;
import com.organization.sso.security.SsoUserDetailsService;
import com.organization.sso.users.AccountStatus;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import com.organization.sso.users.UserCredential;
import com.organization.sso.users.UserCredentialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GroundOpsAuthenticationProviderTest {

    @Mock
    private ObjectProvider<GroundOpsIdentityProvider> identityProvider;
    @Mock
    private GroundOpsIdentityProvider provider;
    @Mock
    private GroundOpsUserProvisioningService provisioningService;
    @Mock
    private SsoUserRepository userRepository;
    @Mock
    private UserCredentialRepository credentialRepository;
    @Mock
    private UserRoleRepository userRoleRepository;
    @Mock
    private SsoUserDetailsService userDetailsService;
    @Mock
    private PasswordEncoder passwordEncoder;

    private GroundOpsAuthenticationProvider authenticationProvider;

    @BeforeEach
    void setUp() {
        authenticationProvider = new GroundOpsAuthenticationProvider(identityProvider, provisioningService,
                userRepository, credentialRepository, userRoleRepository, userDetailsService,
                passwordEncoder, Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void authenticatesActiveGroundOpsEmployeeWithoutStoringCredentialsLocally() {
        GroundOpsIdentity identity = identity(true, "PLAINTEXT");
        SsoUser user = localUser(AccountStatus.ACTIVE, false);
        when(identityProvider.getIfAvailable()).thenReturn(provider);
        when(provider.findByUsername("employee1")).thenReturn(Optional.of(identity));
        when(provider.verifyPassword("employee1", "secret")).thenReturn(true);
        when(userRepository.findByUsernameIgnoreCase("employee1")).thenReturn(Optional.of(user));
        when(credentialRepository.findByUserId(user.getId())).thenReturn(Optional.empty());
        when(provisioningService.provision(identity)).thenReturn(user);
        when(userRoleRepository.findRoleCodesByUserId(user.getId()))
                .thenReturn(List.of("GROUNDOPS_FIELD_OFFICER"));

        Authentication result = authenticationProvider.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("employee1", "secret"));

        assertThat(result.isAuthenticated()).isTrue();
        assertThat(result.getPrincipal()).isInstanceOf(com.organization.sso.security.SsoUserPrincipal.class);
        com.organization.sso.security.SsoUserPrincipal principal =
                (com.organization.sso.security.SsoUserPrincipal) result.getPrincipal();
        assertThat(principal.getUserId()).isEqualTo(user.getId());
        assertThat(principal.getPassword()).isNull();
        assertThat(principal.getRoleCodes()).containsExactly("GROUNDOPS_FIELD_OFFICER");
        verify(provisioningService).provision(identity);
    }

    @Test
    void rejectsInvalidGroundOpsPassword() {
        when(identityProvider.getIfAvailable()).thenReturn(provider);
        when(provider.findByUsername("employee1")).thenReturn(Optional.of(identity(true, "PLAINTEXT")));
        when(provider.verifyPassword("employee1", "wrong")).thenReturn(false);
        when(userRepository.findByUsernameIgnoreCase("employee1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationProvider.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("employee1", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
        verify(provisioningService, never()).provision(any());
    }

    @Test
    void rejectsInactiveGroundOpsEmployee() {
        when(identityProvider.getIfAvailable()).thenReturn(provider);
        when(provider.findByUsername("employee1")).thenReturn(Optional.of(identity(false, "PLAINTEXT")));
        when(userRepository.findByUsernameIgnoreCase("employee1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationProvider.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("employee1", "secret")))
                .isInstanceOf(DisabledException.class);
    }

    @Test
    void fallsBackToLocalSsoAccountWhenUsernameIsNotInGroundOps() {
        when(identityProvider.getIfAvailable()).thenReturn(provider);
        when(provider.findByUsername("sso.admin")).thenReturn(Optional.empty());
        when(userDetailsService.loadUserByUsername("sso.admin"))
                .thenThrow(new UsernameNotFoundException("Invalid credentials"));

        assertThatThrownBy(() -> authenticationProvider.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("sso.admin", "password")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void rejectsLocallyLockedEmployeeEvenWhenGroundOpsPasswordMatches() {
        SsoUser locked = localUser(AccountStatus.LOCKED, true);
        when(identityProvider.getIfAvailable()).thenReturn(provider);
        when(provider.findByUsername("employee1")).thenReturn(Optional.of(identity(true, "PLAINTEXT")));
        when(userRepository.findByUsernameIgnoreCase("employee1")).thenReturn(Optional.of(locked));

        assertThatThrownBy(() -> authenticationProvider.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("employee1", "secret")))
                .isInstanceOf(org.springframework.security.authentication.LockedException.class);
        verify(provider, never()).verifyPassword(eq("employee1"), any());
    }

    private GroundOpsIdentity identity(boolean active, String format) {
        return new GroundOpsIdentity("ext-1", "employee1", "Field", "Officer", null,
                "9999999999", "role-1", "Field Officer", "GH123",
                "L1001", "India", "L2001", "West 1", "L30009", "BHOPAL",
                "L4001", "Guna", "L5001", "FOT One", "tenant-1", "GroundOps",
                active, format);
    }

    private SsoUser localUser(AccountStatus status, boolean locked) {
        SsoUser user = new SsoUser();
        user.setId(UUID.randomUUID());
        user.setUsername("employee1");
        user.setDisplayName("Field Officer");
        user.setStatus(status);
        user.setAccountLocked(locked);
        return user;
    }
}
