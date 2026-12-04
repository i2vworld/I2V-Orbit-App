package com.organization.sso.mfa;

import com.organization.sso.security.CurrentUser;
import com.organization.sso.security.LoginCompletionService;
import com.organization.sso.security.SsoUserPrincipal;
import com.organization.sso.sessions.SsoSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

@Controller
public class MfaPageController {

    private final MfaService mfaService;
    private final LoginCompletionService loginCompletionService;
    private final CurrentUser currentUser;
    private final HttpSessionRequestCache requestCache = new HttpSessionRequestCache();

    public MfaPageController(MfaService mfaService,
                             LoginCompletionService loginCompletionService,
                             CurrentUser currentUser) {
        this.mfaService = mfaService;
        this.loginCompletionService = loginCompletionService;
        this.currentUser = currentUser;
    }

    @GetMapping("/mfa")
    public String challenge(HttpServletRequest request, Model model) {
        SsoUserPrincipal principal = principal();
        if (principal == null) {
            return "redirect:/sso/login";
        }
        HttpSession session = request.getSession(false);
        if (session != null && Boolean.TRUE.equals(
                session.getAttribute(SsoSessionService.MFA_VERIFIED_ATTRIBUTE))
                && !Boolean.TRUE.equals(session.getAttribute(
                SsoSessionService.MFA_PENDING_ATTRIBUTE))) {
            return "redirect:/";
        }
        model.addAttribute("username", principal.getUsername());
        return "mfa";
    }

    @PostMapping("/mfa")
    public String verify(@RequestParam String code, HttpServletRequest request,
                         HttpServletResponse response, Model model) {
        SsoUserPrincipal principal = principal();
        if (principal == null) {
            return "redirect:/sso/login";
        }
        MfaService.VerificationResult result = mfaService.verify(principal.getUserId(), code, request);
        if (result == MfaService.VerificationResult.SUCCESS) {
            loginCompletionService.completeLogin(principal.getUserId(), request);
            return "redirect:" + continueUrl(request, response);
        }
        model.addAttribute("username", principal.getUsername());
        model.addAttribute("error", result == MfaService.VerificationResult.LOCKED
                ? "Too many invalid codes. Try again later."
                : "The verification code is invalid.");
        return "mfa";
    }

    @GetMapping("/mfa/setup")
    public String setup(HttpServletRequest request, Model model) {
        SsoUserPrincipal principal = principal();
        if (principal == null) {
            return "redirect:/sso/login";
        }
        MfaService.MfaStatus status = mfaService.status(principal.getUserId());
        if (status.enabled() && !isPending(request)) {
            return "redirect:/";
        }
        MfaService.Enrollment enrollment = mfaService.startEnrollment(principal.getUserId(), request);
        model.addAttribute("secret", enrollment.secret());
        model.addAttribute("otpauthUri", enrollment.otpauthUri());
        model.addAttribute("username", principal.getUsername());
        return "mfa-setup";
    }

    @PostMapping("/mfa/setup")
    public String confirmSetup(@RequestParam String code, HttpServletRequest request,
                               HttpServletResponse response, Model model) {
        SsoUserPrincipal principal = principal();
        if (principal == null) {
            return "redirect:/sso/login";
        }
        try {
            List<String> codes = mfaService.confirmEnrollment(principal.getUserId(), code, request);
            boolean pending = isPending(request);
            if (pending) {
                loginCompletionService.completeLogin(principal.getUserId(), request);
            }
            model.addAttribute("recoveryCodes", codes);
            model.addAttribute("continueUrl", pending ? continueUrl(request, response) : "/");
            return "mfa-recovery-codes";
        } catch (com.organization.sso.exceptions.ApiException ex) {
            MfaService.Enrollment enrollment = mfaService.startEnrollment(principal.getUserId(), request);
            model.addAttribute("secret", enrollment.secret());
            model.addAttribute("otpauthUri", enrollment.otpauthUri());
            model.addAttribute("username", principal.getUsername());
            model.addAttribute("error", ex.getMessage());
            return "mfa-setup";
        }
    }

    private SsoUserPrincipal principal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof SsoUserPrincipal principal) {
            return principal;
        }
        return null;
    }

    private boolean isPending(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && Boolean.TRUE.equals(
                session.getAttribute(SsoSessionService.MFA_PENDING_ATTRIBUTE));
    }

    private String continueUrl(HttpServletRequest request, HttpServletResponse response) {
        SavedRequest savedRequest = requestCache.getRequest(request, response);
        if (savedRequest != null) {
            requestCache.removeRequest(request, response);
            return savedRequest.getRedirectUrl();
        }
        return "/";
    }
}
