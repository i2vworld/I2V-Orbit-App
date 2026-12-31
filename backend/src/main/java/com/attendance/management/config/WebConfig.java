package com.attendance.management.config;

import com.attendance.management.security.BearerTokenInterceptor;
import com.attendance.management.security.JwtService;
import com.attendance.management.security.WorkspaceAccessService;
import com.attendance.management.security.WorkspaceScopeFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final String[] allowedOrigins;
    private final ObjectProvider<JwtService> jwtServiceProvider;
    private final ObjectProvider<WorkspaceAccessService> workspaceAccessServiceProvider;
    private final ObjectProvider<WorkspaceScopeFilter> workspaceScopeFilterProvider;
    private final ObjectMapper objectMapper;

    public WebConfig(
            @Value("${app.cors.allowed-origins}") String allowedOrigins,
            ObjectProvider<JwtService> jwtServiceProvider,
            ObjectProvider<WorkspaceAccessService> workspaceAccessServiceProvider,
            ObjectProvider<WorkspaceScopeFilter> workspaceScopeFilterProvider,
            ObjectMapper objectMapper) {
        this.allowedOrigins = allowedOrigins.split("\\s*,\\s*");
        this.jwtServiceProvider = jwtServiceProvider;
        this.workspaceAccessServiceProvider = workspaceAccessServiceProvider;
        this.workspaceScopeFilterProvider = workspaceScopeFilterProvider;
        this.objectMapper = objectMapper;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("Content-Type", "Accept", "Authorization",
                        "X-Requested-With", "X-CSRF-TOKEN")
                .exposedHeaders("WWW-Authenticate", "Location")
                .maxAge(3600);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        JwtService jwtService = jwtServiceProvider.getIfAvailable();
        if (jwtService != null) {
            registry.addInterceptor(new BearerTokenInterceptor(
                            jwtService,
                            objectMapper,
                            workspaceAccessServiceProvider.getIfAvailable(),
                            workspaceScopeFilterProvider.getIfAvailable()))
                    .addPathPatterns("/api/**")
                    // /api/v1 is the embedded SSO control plane and has its own
                    // OAuth2 resource-server filter chain.
                    // Uploaded media is served by unguessable stored filenames so
                    // mobile image components can load it without an auth header.
                    .excludePathPatterns(
                            "/api/v1/**",
                            "/api/mobile/workspace/expenses/proofs/**",
                            "/api/mobile/farmer-meetings/photos/**");
        }
    }
}
