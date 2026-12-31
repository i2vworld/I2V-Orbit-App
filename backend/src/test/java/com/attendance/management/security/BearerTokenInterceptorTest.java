package com.attendance.management.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BearerTokenInterceptorTest {

    private static final String TEST_SECRET =
            "test-only-jwt-signing-key-with-more-than-32-bytes";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final JwtService jwtService =
            new JwtService(objectMapper, TEST_SECRET, 3_600_000L, true);
    private final BearerTokenInterceptor interceptor =
            new BearerTokenInterceptor(jwtService, objectMapper);

    @Test
    void nonAdminTokenCanReadScopedAttendanceApis() throws Exception {
        MockHttpServletRequest request = request("/api/attendance/meta", "Head Office");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
    }

    @Test
    void administratorTokenCanReadNormalApis() throws Exception {
        MockHttpServletRequest request = request("/api/attendance/meta", "Admin");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
    }

    @Test
    void nonAdminTokenCanReadNonAttendanceApis() throws Exception {
        MockHttpServletRequest request = request("/api/expenses/dashboard", "Head Office");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
    }

    @Test
    void nonAdminTokenCannotCallAdminApis() throws Exception {
        MockHttpServletRequest request = request("/api/admin/users", "Head Office");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("Administrator role is required");
    }

    @Test
    void administratorTokenCanCallAdminApis() throws Exception {
        MockHttpServletRequest request = request("/api/admin/users", "Administrator");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
    }

    @Test
    void mobileLoginIsPublic() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/api/auth/mobile/login");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
    }

    @Test
    void operationsManagerCanUseVendorAndGeoApisOnly() throws Exception {
        WorkspaceAccessService accessService = mock(WorkspaceAccessService.class);
        WorkspaceAccess manager = new WorkspaceAccess(
                "i00387", WorkspaceRole.OPERATIONS_MANAGER, false,
                java.util.Set.of("i00387"), null, null);
        when(accessService.resolve(eq("I00387"), anyString())).thenReturn(manager);
        BearerTokenInterceptor scoped = new BearerTokenInterceptor(
                jwtService, objectMapper, accessService, null);

        assertThat(scoped.preHandle(
                request("GET", "/api/admin/vendors", "Operations Manager"),
                new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(scoped.preHandle(
                request("GET", "/api/admin/vendors/context", "Operations Manager"),
                new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(scoped.preHandle(
                request("POST", "/api/admin/vendors", "Operations Manager"),
                new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(scoped.preHandle(
                request("GET", "/api/admin/geo", "Operations Manager"),
                new MockHttpServletResponse(), new Object())).isTrue();

        MockHttpServletResponse forbidden = new MockHttpServletResponse();
        assertThat(scoped.preHandle(
                request("GET", "/api/admin/users", "Operations Manager"),
                forbidden, new Object())).isFalse();
        assertThat(forbidden.getStatus()).isEqualTo(403);

        MockHttpServletResponse writeGeoForbidden = new MockHttpServletResponse();
        assertThat(scoped.preHandle(
                request("POST", "/api/admin/geo/units", "Operations Manager"),
                writeGeoForbidden, new Object())).isFalse();
        assertThat(writeGeoForbidden.getStatus()).isEqualTo(403);
    }

    @Test
    void missingTokenIsRejected() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/attendance/meta");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(401);
    }

    private MockHttpServletRequest request(String path, String role) {
        return request("GET", path, role);
    }

    private MockHttpServletRequest request(String method, String path, String role) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        String token = jwtService.issueToken("user-1", "I00387", role,
                jwtService.expiresAtEpochMillis());
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }
}
