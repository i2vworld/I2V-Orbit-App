package com.organization.sso.security;

import com.organization.sso.sessions.SsoSessionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class MfaEnforcementFilter extends OncePerRequestFilter {

    private static final RequestMatcher AUTHORIZE_MATCHER =
            new AntPathRequestMatcher("/oauth2/authorize", "GET");

    private final MfaPolicyService mfaPolicyService;
    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();
    private final RequestCache requestCache = new HttpSessionRequestCache();

    public MfaEnforcementFilter(MfaPolicyService mfaPolicyService) {
        this.mfaPolicyService = mfaPolicyService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !AUTHORIZE_MATCHER.matches(request);
    }


    private void replaceForAuthorization(SsoUserPrincipal principal, Authentication authentication,
                                         HttpSession session) {
        if (SecurityContextHolder.getContext().getAuthentication() == null
                || !(SecurityContextHolder.getContext().getAuthentication().getPrincipal()
                instanceof SsoUserPrincipal)) {
            return;
        }
        Object sessionValue = session == null ? null : session.getAttribute(SsoSessionService.SESSION_ATTRIBUTE);
        String sid = sessionValue == null
                ? (principal.getSsoSessionId() == null ? "" : principal.getSsoSessionId())
                : sessionValue.toString();
        String compositeUsername = principal.getUserId().toString() + "|" + sid;
        org.springframework.security.core.userdetails.User serializablePrincipal =
                new org.springframework.security.core.userdetails.User(
                        compositeUsername, "", true, true, true, true, authentication.getAuthorities());
        UsernamePasswordAuthenticationToken replacement = UsernamePasswordAuthenticationToken.authenticated(
                serializablePrincipal, null, authentication.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(replacement);
    }

    private void proceedAndRestore(HttpServletRequest request, HttpServletResponse response,
                                   FilterChain filterChain, Authentication original)
            throws IOException, ServletException {
        try {
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.getContext().setAuthentication(original);
            try {
                securityContextRepository.saveContext(SecurityContextHolder.getContext(),
                        request, response);
            } catch (RuntimeException ignored) {
                // The response may already be committed; the in-memory context is still restored.
            }
        }
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken
                || !(authentication.getPrincipal() instanceof SsoUserPrincipal principal)) {
            filterChain.doFilter(request, response);
            return;
        }
        HttpSession session = request.getSession(true);
        if (Boolean.TRUE.equals(session.getAttribute(SsoSessionService.MFA_VERIFIED_ATTRIBUTE))) {
            replaceForAuthorization(principal, authentication, session);
            proceedAndRestore(request, response, filterChain, authentication);
            return;
        }
        MfaPolicyService.Requirement requirement = mfaPolicyService.requirement(
                principal.getUserId(), principal.getRoleCodes());
        if (requirement == MfaPolicyService.Requirement.NONE) {
            session.setAttribute(SsoSessionService.MFA_VERIFIED_ATTRIBUTE, true);
            replaceForAuthorization(principal, authentication, session);
            proceedAndRestore(request, response, filterChain, authentication);
            return;
        }
        session.setAttribute(SsoSessionService.MFA_PENDING_ATTRIBUTE, true);
        session.setAttribute(SsoSessionService.AUTHENTICATED_USER_ATTRIBUTE,
                principal.getUserId().toString());
        session.setAttribute(SsoSessionService.MFA_SETUP_REQUIRED_ATTRIBUTE,
                requirement == MfaPolicyService.Requirement.ENROLL);
        // Preserve the original authorization request. Without this, an
        // already-authenticated but not-yet-MFA-verified user who hits
        // /oauth2/authorize is sent to /mfa and, after verification, falls
        // back to "/" instead of returning to the OAuth flow.
        requestCache.saveRequest(request, response);
        response.sendRedirect(requirement == MfaPolicyService.Requirement.ENROLL
                ? "/mfa/setup" : "/mfa");
    }
}
