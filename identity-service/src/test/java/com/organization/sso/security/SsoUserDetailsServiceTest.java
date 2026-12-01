package com.organization.sso.security;

import com.organization.sso.config.SsoProperties;
import com.organization.sso.roles.UserRoleRepository;
import com.organization.sso.users.AccountStatus;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import com.organization.sso.users.UserCredential;
import com.organization.sso.users.UserCredentialRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.DisabledException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SsoUserDetailsServiceTest {

    @Mock
    private SsoUserRepository userRepository;
    @Mock
    private UserCredentialRepository credentialRepository;
    @Mock
    private UserRoleRepository userRoleRepository;

    @Test
    void allowsInternalPrincipalLoadForExternallyAuthenticatedEmployee() {
        SsoUser user = user(AccountStatus.ACTIVE);
        UserCredential credential = new UserCredential();
        credential.setUserId(user.getId());
        credential.setPasswordHash(null);
        credential.setMustChangePassword(false);
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(credentialRepository.findByUserId(user.getId())).thenReturn(Optional.of(credential));
        when(userRoleRepository.findRoleCodesByUserId(user.getId()))
                .thenReturn(List.of("GROUNDOPS_EMPLOYEE"));

        SsoUserDetailsService service = service();

        SsoUserPrincipal principal = service.loadByUserId(user.getId());
        assertThat(principal.getUserId()).isEqualTo(user.getId());
        assertThat(principal.getPassword()).isNull();
        assertThat(principal.getRoleCodes()).containsExactly("GROUNDOPS_EMPLOYEE");
    }

    @Test
    void stillRejectsPasswordLoginForEmployeeWithoutLocalPassword() {
        SsoUser user = user(AccountStatus.ACTIVE);
        UserCredential credential = new UserCredential();
        credential.setUserId(user.getId());
        credential.setPasswordHash(null);
        when(userRepository.findByUsernameIgnoreCase("employee1")).thenReturn(Optional.of(user));
        when(credentialRepository.findByUserId(user.getId())).thenReturn(Optional.of(credential));

        assertThatThrownBy(() -> service().loadUserByUsername("employee1"))
                .isInstanceOf(DisabledException.class);
    }

    private SsoUserDetailsService service() {
        return new SsoUserDetailsService(userRepository, credentialRepository, userRoleRepository,
                new SsoProperties(), Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC));
    }

    private SsoUser user(AccountStatus status) {
        SsoUser user = new SsoUser();
        user.setId(UUID.randomUUID());
        user.setUsername("employee1");
        user.setDisplayName("Employee One");
        user.setStatus(status);
        return user;
    }
}
