package com.organization.sso.security;

import com.organization.sso.sessions.SsoSessionService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class SsoLoginSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    private final MfaPolicyService mfaPolicyService;
    private final LoginCompletionService loginCompletionService;

    public SsoLoginSuccessHandler(MfaPolicyService mfaPolicyService,
                                  LoginCompletionService loginCompletionService) {
        this.mfaPolicyService = mfaPolicyService;
        this.loginCompletionService = loginCompletionService;
        setDefaultTargetUrl("/");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws ServletException, IOException {
        if (!(authentication.getPrincipal() instanceof SsoUserPrincipal principal)) {
            response.sendRedirect("/");
            return;
        }
        MfaPolicyService.Requirement requirement = mfaPolicyService.requirement(
                principal.getUserId(), principal.getRoleCodes());
        if (requirement != MfaPolicyService.Requirement.NONE) {
            HttpSession session = request.getSession(true);
            session.setAttribute(SsoSessionService.MFA_PENDING_ATTRIBUTE, true);
            session.setAttribute(SsoSessionService.MFA_SETUP_REQUIRED_ATTRIBUTE,
                    requirement == MfaPolicyService.Requirement.ENROLL);
            session.setAttribute(SsoSessionService.AUTHENTICATED_USER_ATTRIBUTE,
                    principal.getUserId().toString());
            response.sendRedirect(requirement == MfaPolicyService.Requirement.ENROLL
                    ? "/mfa/setup" : "/mfa");
            return;
        }
        loginCompletionService.completeLogin(principal.getUserId(), request);
        super.onAuthenticationSuccess(request, response, authentication);
    }
}
