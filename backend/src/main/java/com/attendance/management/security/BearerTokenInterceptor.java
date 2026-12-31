package com.attendance.management.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Locale;

/** Protects API calls with the JWT returned by /api/auth/login. */
public class BearerTokenInterceptor implements HandlerInterceptor {

    private static final String LOGIN_PATH = "/api/auth/login";
    private static final String MOBILE_LOGIN_PATH = "/api/auth/mobile/login";
    private static final String SSO_EXCHANGE_PATH = "/api/auth/sso/exchange";

    private final JwtService jwtService;
    private final ObjectMapper objectMapper;
    private final WorkspaceAccessService accessService;
    private final WorkspaceScopeFilter scopeFilter;

    public BearerTokenInterceptor(JwtService jwtService, ObjectMapper objectMapper) {
        this(jwtService, objectMapper, null, null);
    }

    public BearerTokenInterceptor(JwtService jwtService,
                                  ObjectMapper objectMapper,
                                  WorkspaceAccessService accessService,
                                  WorkspaceScopeFilter scopeFilter) {
        this.jwtService = jwtService;
        this.objectMapper = objectMapper;
        this.accessService = accessService;
        this.scopeFilter = scopeFilter;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())
                || LOGIN_PATH.equals(request.getRequestURI())
                || MOBILE_LOGIN_PATH.equals(request.getRequestURI())
                || SSO_EXCHANGE_PATH.equals(request.getRequestURI())) {
            return true;
        }

        if (!jwtService.isEnforcementEnabled()) {
            return true;
        }

        if (!jwtService.isConfigured()) {
            writeProblem(response, HttpStatus.SERVICE_UNAVAILABLE,
                    "Authentication is not configured. Set AUTH_JWT_SECRET.");
            return false;
        }

        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = authorization.substring(7).trim();
            if (jwtService.isValid(token)) {
                String role = jwtService.roleOf(token);
                String username = jwtService.subjectOf(token);
                WorkspaceAccess access = accessService == null
                        ? fallbackAccess(username, role)
                        : accessService.resolve(username, role);
                if (requiresAdministrator(request.getRequestURI())
                        && !canAccessAdminPath(access, request)) {
                    writeProblem(response, HttpStatus.FORBIDDEN,
                            "Administrator role is required for this module.");
                    return false;
                }

                List<GrantedAuthority> authorities = List.of(
                        new SimpleGrantedAuthority("ROLE_" + access.role().name()));
                SecurityContextHolder.getContext().setAuthentication(
                        new UsernamePasswordAuthenticationToken(access, token, authorities));
                if (scopeFilter != null) {
                    scopeFilter.activate(access);
                }
                return true;
            }
        }

        writeProblem(response, HttpStatus.UNAUTHORIZED, "A valid Bearer token is required.");
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request,
                                HttpServletResponse response,
                                Object handler,
                                Exception ex) {
        if (scopeFilter != null) {
            scopeFilter.deactivate();
        }
        SecurityContextHolder.clearContext();
    }

    private static boolean requiresAdministrator(String path) {
        return path.equals("/api/admin") || path.startsWith("/api/admin/");
    }

    /**
     * Operations Managers may manage vendors and read the Geo catalogs used
     * by the vendor form, but remain locked out of all other Admin modules.
     */
    private static boolean canAccessAdminPath(WorkspaceAccess access,
                                              HttpServletRequest request) {
        if (access.isAdmin()) {
            return true;
        }
        if (access.role() != WorkspaceRole.OPERATIONS_MANAGER) {
            return false;
        }
        String path = request.getRequestURI();
        if (path.equals("/api/admin/vendors") || path.startsWith("/api/admin/vendors/")) {
            return true;
        }
        return "GET".equalsIgnoreCase(request.getMethod())
                && path.equals("/api/admin/geo");
    }

    private static WorkspaceAccess fallbackAccess(String username, String role) {
        return isAdministrator(role)
                ? WorkspaceAccess.admin(username)
                : WorkspaceAccess.employee(username);
    }

    private static boolean isAdministrator(String role) {
        if (role == null) {
            return false;
        }
        String normalized = role.trim().toLowerCase(Locale.ROOT);
        return normalized.equals("admin") || normalized.equals("administrator");
    }

    private void writeProblem(
            HttpServletResponse response,
            HttpStatus status,
            String detail) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/problem+json");
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(switch (status) {
            case UNAUTHORIZED -> "Unauthorized";
            case FORBIDDEN -> "Forbidden";
            default -> "Authentication not configured";
        });
        problem.setType(URI.create("https://attendance.local/problems/" + status.value()));
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
