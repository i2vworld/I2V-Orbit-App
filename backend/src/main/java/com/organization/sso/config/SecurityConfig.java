package com.organization.sso.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.organization.sso.applications.OAuthClientRepository;
import com.organization.sso.applications.SsoApplicationRepository;
import com.organization.sso.authentication.groundops.GroundOpsAuthenticationProvider;
import com.organization.sso.roles.UserApplicationAccessRepository;
import com.organization.sso.security.ApplicationAccessFilter;
import com.organization.sso.security.JsonAccessDeniedHandler;
import com.organization.sso.security.JsonAuthenticationEntryPoint;
import com.organization.sso.security.LoginRateLimitFilter;
import com.organization.sso.security.MfaEnforcementFilter;
import com.organization.sso.security.MfaPolicyService;
import com.organization.sso.security.RateLimitService;
import com.organization.sso.security.SsoJwtAuthenticationConverter;
import com.organization.sso.security.SsoLoginFailureHandler;
import com.organization.sso.security.SsoLoginSuccessHandler;
import com.organization.sso.security.SsoLogoutHandler;
import com.organization.sso.security.SsoOidcLogoutSuccessHandler;
import com.organization.sso.security.SsoOidcUserInfoMapper;
import com.organization.sso.security.SsoSessionActivityFilter;
import com.organization.sso.security.UserAuthorityService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configurers.OAuth2AuthorizationServerConfigurer;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configurers.OidcLogoutEndpointConfigurer;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.RegisterSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    public SessionAuthenticationStrategy sessionAuthenticationStrategy(SessionRegistry sessionRegistry) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                new RegisterSessionAuthenticationStrategy(sessionRegistry)));
    }

    @Bean
    public SsoSessionActivityFilter ssoSessionActivityFilter(
            com.organization.sso.sessions.SsoSessionService sessionService) {
        return new SsoSessionActivityFilter(sessionService);
    }

    @Bean
    public MfaEnforcementFilter mfaEnforcementFilter(MfaPolicyService mfaPolicyService) {
        return new MfaEnforcementFilter(mfaPolicyService);
    }

    @Bean
    public LoginRateLimitFilter loginRateLimitFilter(RateLimitService rateLimitService) {
        return new LoginRateLimitFilter(rateLimitService);
    }

    @Bean
    public SsoJwtAuthenticationConverter ssoJwtAuthenticationConverter(
            UserAuthorityService authorityService,
            com.organization.sso.sessions.SsoSessionService sessionService) {
        return new SsoJwtAuthenticationConverter(authorityService, sessionService);
    }

    @Bean
    public ApplicationAccessFilter applicationAccessFilter(
            OAuthClientRepository clientRepository,
            SsoApplicationRepository applicationRepository,
            UserApplicationAccessRepository accessRepository,
            com.organization.sso.users.SsoUserRepository userRepository,
            RegisteredClientRepository registeredClientRepository,
            ObjectMapper objectMapper) {
        return new ApplicationAccessFilter(clientRepository, applicationRepository, accessRepository,
                userRepository, registeredClientRepository, objectMapper);
    }

    @Bean
    @Order(1)
    public org.springframework.security.web.SecurityFilterChain authorizationServerSecurityFilterChain(
            HttpSecurity http,
            SsoSessionActivityFilter sessionActivityFilter,
            MfaEnforcementFilter mfaEnforcementFilter,
            SsoOidcLogoutSuccessHandler oidcLogoutSuccessHandler,
            SsoOidcUserInfoMapper oidcUserInfoMapper,
            SsoJwtAuthenticationConverter jwtAuthenticationConverter,
            JwtDecoder jwtDecoder,
            ApplicationAccessFilter applicationAccessFilter) throws Exception {
        OAuth2AuthorizationServerConfigurer authorizationServerConfigurer =
                OAuth2AuthorizationServerConfigurer.authorizationServer();

        http.securityMatcher(authorizationServerConfigurer.getEndpointsMatcher())
                .with(authorizationServerConfigurer, authorizationServer -> authorizationServer
                        .oidc(oidc -> oidc
                                .logoutEndpoint(logout -> logout.logoutResponseHandler(oidcLogoutSuccessHandler))
                                .userInfoEndpoint(userInfo -> userInfo.userInfoMapper(oidcUserInfoMapper))))
                .authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions.defaultAuthenticationEntryPointFor(
                        new LoginUrlAuthenticationEntryPoint("/sso/login"),
                        new MediaTypeRequestMatcher(MediaType.TEXT_HTML)))
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.decoder(jwtDecoder)
                                .jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .cors(Customizer.withDefaults())
                .headers(headers -> headers.frameOptions(frame -> frame.deny()));

        http.addFilterAfter(sessionActivityFilter, SecurityContextHolderFilter.class);
        http.addFilterAfter(mfaEnforcementFilter, SecurityContextHolderFilter.class);
        // This must run after the security context has been restored from the
        // session, but before the authorization endpoint can issue a code.
        // The endpoint filter has no registered order, so anchor to LogoutFilter,
        // which runs before the authorization endpoint in this chain.
        http.addFilterAfter(applicationAccessFilter,
                org.springframework.security.web.authentication.logout.LogoutFilter.class);
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            JwtDecoder jwtDecoder,
            SsoJwtAuthenticationConverter jwtAuthenticationConverter,
            JsonAuthenticationEntryPoint authenticationEntryPoint,
            JsonAccessDeniedHandler accessDeniedHandler) throws Exception {
        // Only the embedded SSO control plane lives under /api/v1. GroundOps
        // APIs remain under /api/** and are still protected by BearerTokenInterceptor.
        http.securityMatcher("/api/v1/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/api/v1/auth/forgot-password",
                                "/api/v1/auth/reset-password").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.decoder(jwtDecoder)
                                .jwtAuthenticationConverter(jwtAuthenticationConverter))
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        return http.build();
    }

    @Bean
    @Order(3)
    public SecurityFilterChain webSecurityFilterChain(
            HttpSecurity http,
            SsoLoginSuccessHandler loginSuccessHandler,
            SsoLoginFailureHandler loginFailureHandler,
            SsoLogoutHandler logoutHandler,
            SsoSessionActivityFilter sessionActivityFilter,
            LoginRateLimitFilter loginRateLimitFilter,
            SessionAuthenticationStrategy sessionAuthenticationStrategy,
            GroundOpsAuthenticationProvider groundOpsAuthenticationProvider,
            SsoProperties properties) throws Exception {
        StringBuilder formAction = new StringBuilder("'self'");
        for (String origin : properties.getSecurity().getFormActionOrigins()) {
            if (origin != null && !origin.isBlank()) {
                formAction.append(' ').append(origin.trim());
            }
        }
        http.securityMatcher("/sso", "/sso/**", "/logout", "/reset-password",
                        "/mfa", "/mfa/**", "/css/**", "/js/**", "/images/**",
                        "/favicon.ico", "/error", "/webjars/**",
                        "/actuator/health", "/actuator/health/**",
                        "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**")
                .authenticationProvider(groundOpsAuthenticationProvider)
                .csrf(Customizer.withDefaults())
                .cors(Customizer.withDefaults())
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/sso/login", "/sso/logout", "/sso/reset-password",
                                "/reset-password", "/error", "/css/**", "/js/**", "/images/**",
                                "/favicon.ico",
                                "/actuator/health", "/actuator/health/**",
                                "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/sso/login")
                        .loginProcessingUrl("/sso/login")
                        .usernameParameter("username")
                        .passwordParameter("password")
                        .successHandler(loginSuccessHandler)
                        .failureHandler(loginFailureHandler)
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .addLogoutHandler(logoutHandler)
                        .addLogoutHandler(new SecurityContextLogoutHandler())
                        .logoutSuccessUrl("/sso/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("SSO_SESSION"))
                .sessionManagement(session -> session
                        .sessionAuthenticationStrategy(sessionAuthenticationStrategy)
                        .sessionFixation(fixation -> fixation.changeSessionId()))
                .headers(headers -> headers
                        .frameOptions(frame -> frame.deny())
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'self'; img-src 'self' data:; style-src 'self'; "
                                        + "script-src 'self'; frame-ancestors 'none'; base-uri 'self'; "
                                        + "form-action " + formAction)))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(new LoginUrlAuthenticationEntryPoint("/sso/login")));

        http.addFilterAfter(sessionActivityFilter, SecurityContextHolderFilter.class);
        http.addFilterBefore(loginRateLimitFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }


    /**
     * Everything outside the SSO endpoints is left to the existing GroundOps
     * BearerTokenInterceptor and WebMvc configuration. This chain deliberately
     * does not add authentication so adding Spring Security for SSO does not
     * change the behavior of /api/**, static assets, or actuator endpoints.
     */
    @Bean
    @Order(4)
    public SecurityFilterChain groundOpsFallbackSecurityFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/**")
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll());
        return http.build();
    }

    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<SsoSessionActivityFilter>
            disableSessionActivityAutoRegistration(SsoSessionActivityFilter filter) {
        var registration = new org.springframework.boot.web.servlet.FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<MfaEnforcementFilter>
            disableMfaAutoRegistration(MfaEnforcementFilter filter) {
        var registration = new org.springframework.boot.web.servlet.FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<LoginRateLimitFilter>
            disableLoginRateLimitAutoRegistration(LoginRateLimitFilter filter) {
        var registration = new org.springframework.boot.web.servlet.FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<ApplicationAccessFilter>
            disableApplicationAccessAutoRegistration(ApplicationAccessFilter filter) {
        var registration = new org.springframework.boot.web.servlet.FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
    @Bean
    public CorsConfigurationSource corsConfigurationSource(SsoProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.getCors().getAllowedOrigins());
        configuration.setAllowedMethods(properties.getCors().getAllowedMethods());
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept",
                "X-Requested-With", "X-CSRF-TOKEN"));
        configuration.setExposedHeaders(List.of("WWW-Authenticate", "Location"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        source.registerCorsConfiguration("/oauth2/**", configuration);
        source.registerCorsConfiguration("/.well-known/**", configuration);
        return source;
    }
}
