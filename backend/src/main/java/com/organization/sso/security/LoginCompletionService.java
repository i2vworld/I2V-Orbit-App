package com.organization.sso.security;

import com.organization.sso.exceptions.NotFoundException;
import com.organization.sso.sessions.SsoSession;
import com.organization.sso.sessions.SsoSessionService;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class LoginCompletionService {

    private final SsoUserRepository userRepository;
    private final SsoUserDetailsService userDetailsService;
    private final SsoSessionService sessionService;
    private final LoginAttemptService loginAttemptService;

    public LoginCompletionService(SsoUserRepository userRepository,
                                  SsoUserDetailsService userDetailsService,
                                  SsoSessionService sessionService,
                                  LoginAttemptService loginAttemptService) {
        this.userRepository = userRepository;
        this.userDetailsService = userDetailsService;
        this.sessionService = sessionService;
        this.loginAttemptService = loginAttemptService;
    }

    @Transactional
    public SsoSession completeLogin(UUID userId, HttpServletRequest request) {
        SsoUser user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found."));
        SsoUserPrincipal principal = userDetailsService.loadByUserId(userId);
        SsoSession session = sessionService.create(request, principal);
        loginAttemptService.recordSuccess(user, request);
        HttpSession httpSession = request.getSession(true);
        httpSession.setAttribute(SsoSessionService.MFA_VERIFIED_ATTRIBUTE, true);
        httpSession.removeAttribute(SsoSessionService.MFA_PENDING_ATTRIBUTE);
        httpSession.removeAttribute(SsoSessionService.MFA_SETUP_REQUIRED_ATTRIBUTE);
        httpSession.setAttribute(SsoSessionService.AUTHENTICATED_USER_ATTRIBUTE, userId.toString());
        return session;
    }
}
