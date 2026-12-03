package com.organization.sso.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.organization.sso.applications.AccessMode;
import com.organization.sso.applications.ApplicationStatus;
import com.organization.sso.applications.OAuthClient;
import com.organization.sso.applications.OAuthClientRepository;
import com.organization.sso.applications.SsoApplication;
import com.organization.sso.applications.SsoApplicationRepository;
import com.organization.sso.roles.GrantStatus;
import com.organization.sso.roles.UserApplicationAccessRepository;
import com.organization.sso.users.AccountStatus;
import com.organization.sso.users.SsoUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ApplicationAccessFilterTest {

    private final OAuthClientRepository clientRepository = mock(OAuthClientRepository.class);
    private final SsoApplicationRepository applicationRepository = mock(SsoApplicationRepository.class);
    private final UserApplicationAccessRepository accessRepository =
            mock(UserApplicationAccessRepository.class);
    private final SsoUserRepository userRepository = mock(SsoUserRepository.class);
    private final RegisteredClientRepository registeredClientRepository =
            mock(RegisteredClientRepository.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ApplicationAccessFilter filter = new ApplicationAccessFilter(
            clientRepository, applicationRepository, accessRepository, userRepository,
            registeredClientRepository, objectMapper);

    private final UUID userId = UUID.randomUUID();
    private final UUID applicationId = UUID.randomUUID();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void employeeWithoutApplicationAccessIsRedirectedWithAccessDenied() throws Exception {
        prepareClient("PARTNER", false);
        RegisteredClient registeredClient = registeredClient();
        when(registeredClientRepository.findByClientId("partner")).thenReturn(registeredClient);

        MockHttpServletRequest request = authorizeRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean continued = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> continued.set(true));

        assertThat(continued).isFalse();
        assertThat(response.getStatus()).isEqualTo(302);
        assertThat(response.getRedirectedUrl())
                .contains("error=access_denied")
                .contains("state=state-123");
    }

    @Test
    void employeeWithApplicationAccessContinues() throws Exception {
        prepareClient("PARTNER", true);

        MockHttpServletRequest request = authorizeRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean continued = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> continued.set(true));

        assertThat(continued).isTrue();
    }

    @Test
    void superAdminBypassesApplicationGrantCheck() throws Exception {
        prepareClient("PARTNER", false);
        authenticate(Set.of("SUPER_ADMIN"));

        MockHttpServletRequest request = authorizeRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean continued = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> continued.set(true));

        assertThat(continued).isTrue();
    }

    @Test
    void groundOpsApplicationRequiresAdminRole() throws Exception {
        prepareClient("GROUNDOPS", false);

        MockHttpServletRequest request = authorizeRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean continued = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> continued.set(true));

        assertThat(continued).isFalse();
        assertThat(response.getStatus()).isEqualTo(302);
        assertThat(response.getRedirectedUrl()).contains("error=access_denied");
    }

    @Test
    void groundOpsAdminRoleCanUseGroundOpsApplication() throws Exception {
        prepareClient("GROUNDOPS", false);
        authenticate(Set.of("GROUNDOPS_ADMIN"));

        MockHttpServletRequest request = authorizeRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean continued = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> continued.set(true));

        assertThat(continued).isTrue();
    }

    @Test
    void serializableSessionPrincipalStillEnforcesAdminOnly() throws Exception {
        prepareClient("GROUNDOPS", false);
        User sessionPrincipal = new User(
                userId + "|session-id", "",
                List.of(new SimpleGrantedAuthority("ROLE_GROUNDOPS_HEAD_OFFICE")));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        sessionPrincipal, null, sessionPrincipal.getAuthorities()));

        MockHttpServletRequest request = authorizeRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean continued = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> continued.set(true));

        assertThat(continued).isFalse();
        assertThat(response.getRedirectedUrl()).contains("error=access_denied");
    }

    @Test
    void serializableSessionPrincipalWithAdminAuthorityCanUseGroundOps() throws Exception {
        prepareClient("GROUNDOPS", false);
        User sessionPrincipal = new User(
                userId + "|session-id", "",
                List.of(new SimpleGrantedAuthority("ROLE_GROUNDOPS_ADMIN")));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        sessionPrincipal, null, sessionPrincipal.getAuthorities()));

        MockHttpServletRequest request = authorizeRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean continued = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> continued.set(true));

        assertThat(continued).isTrue();
    }

    @Test
    void serializableSessionPrincipalUsesUserIdForSelectedAccess() throws Exception {
        prepareClient("PARTNER", true);
        User sessionPrincipal = new User(
                userId + "|session-id", "",
                List.of(new SimpleGrantedAuthority("ROLE_GROUNDOPS_HEAD_OFFICE")));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        sessionPrincipal, null, sessionPrincipal.getAuthorities()));

        MockHttpServletRequest request = authorizeRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean continued = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> continued.set(true));

        assertThat(continued).isTrue();
    }

    @Test
    void allEmployeesApplicationAllowsNonAdminEmployee() throws Exception {
        prepareClient("PARTNER_ALL", AccessMode.ALL_EMPLOYEES, false);

        MockHttpServletRequest request = authorizeRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean continued = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> continued.set(true));

        assertThat(continued).isTrue();
    }

    private void prepareClient(String applicationCode, boolean granted) {
        prepareClient(applicationCode,
                "GROUNDOPS".equalsIgnoreCase(applicationCode)
                        ? AccessMode.ADMIN_ONLY : AccessMode.SELECTED_EMPLOYEES,
                granted);
    }

    private void prepareClient(String applicationCode, AccessMode accessMode, boolean granted) {
        OAuthClient client = new OAuthClient();
        client.setId(UUID.randomUUID());
        client.setApplicationId(applicationId);
        client.setClientId("partner");
        client.setStatus(ApplicationStatus.ACTIVE);

        SsoApplication application = new SsoApplication();
        application.setId(applicationId);
        application.setApplicationCode(applicationCode);
        application.setAccessMode(accessMode);

        when(clientRepository.findByClientId("partner")).thenReturn(Optional.of(client));
        when(applicationRepository.findById(applicationId)).thenReturn(Optional.of(application));
        when(accessRepository.existsByUserIdAndApplicationIdAndStatus(
                userId, applicationId, GrantStatus.ACTIVE)).thenReturn(granted);
        when(registeredClientRepository.findByClientId("partner"))
                .thenReturn(registeredClient());

        authenticate(Set.of("GROUNDOPS_HEAD_OFFICE"));
    }

    private void authenticate(Set<String> roles) {
        SsoUserPrincipal principal = new SsoUserPrincipal(
                userId, "I00387", null, "Test User", "test@example.com", false,
                AccountStatus.ACTIVE, false, false, false, false, false, roles, null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal, null, principal.getAuthorities()));
    }

    private MockHttpServletRequest authorizeRequest() {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/oauth2/authorize");
        request.setParameter("client_id", "partner");
        request.setParameter("redirect_uri", "https://partner.example/callback");
        request.setParameter("state", "state-123");
        return request;
    }

    private RegisteredClient registeredClient() {
        return RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId("partner")
                .clientName("Partner")
                .redirectUri("https://partner.example/callback")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .build();
    }
}
