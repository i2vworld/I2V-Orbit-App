package com.organization.sso.authentication;

import com.organization.sso.config.SsoProperties;
import com.organization.sso.exceptions.ApiException;
import com.organization.sso.password.PasswordService;
import com.organization.sso.security.CurrentUser;
import com.organization.sso.security.SsoLogoutHandler;
import com.organization.sso.users.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PageController {

    private final UserService userService;
    private final PasswordService passwordService;
    private final CurrentUser currentUser;
    private final SsoLogoutHandler ssoLogoutHandler;
    private final SsoProperties properties;

    public PageController(UserService userService, PasswordService passwordService,
                          CurrentUser currentUser, SsoLogoutHandler ssoLogoutHandler,
                          SsoProperties properties) {
        this.userService = userService;
        this.passwordService = passwordService;
        this.currentUser = currentUser;
        this.ssoLogoutHandler = ssoLogoutHandler;
        this.properties = properties;
    }

    @GetMapping("/sso/login")
    public String login() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            return "redirect:/sso";
        }
        return "login";
    }

    @GetMapping("/sso/logout")
    public String logout(@RequestParam(name = "post_logout_redirect_uri", required = false)
                         String postLogoutRedirectUri,
                         HttpServletRequest request,
                         HttpServletResponse response,
                         Authentication authentication) {
        ssoLogoutHandler.logout(request, response, authentication);
        new SecurityContextLogoutHandler().logout(request, response, authentication);
        new CookieClearingLogoutHandler("SSO_SESSION").logout(request, response, authentication);

        String redirect = "/sso/login?logout";
        if (postLogoutRedirectUri != null
                && properties.getBootstrap().getGroundopsClient()
                        .getPostLogoutRedirectUris().contains(postLogoutRedirectUri)) {
            redirect = postLogoutRedirectUri;
        }
        return "redirect:" + redirect;
    }

    @GetMapping("/sso")
    public String home(Model model) {
        var user = userService.get(currentUser.userId());
        model.addAttribute("user", user);
        model.addAttribute("sessionId", currentUser.sessionId());
        return "home";
    }

    @GetMapping({"/sso/reset-password", "/reset-password"})
    public String resetPasswordPage(@RequestParam(required = false) String token, Model model) {
        model.addAttribute("token", token == null ? "" : token);
        return "reset-password";
    }

    @PostMapping({"/sso/reset-password", "/reset-password"})
    public String resetPassword(@RequestParam String token,
                                @RequestParam String newPassword,
                                @RequestParam String confirmPassword,
                                HttpServletRequest request,
                                Model model) {
        if (!newPassword.equals(confirmPassword)) {
            model.addAttribute("token", token);
            model.addAttribute("error", "The new password and confirmation do not match.");
            return "reset-password";
        }
        try {
            passwordService.resetPassword(token, newPassword, request);
            model.addAttribute("success", "Your password has been changed. You can now sign in.");
            return "reset-password";
        } catch (ApiException ex) {
            model.addAttribute("token", token);
            model.addAttribute("error", ex.getMessage());
            return "reset-password";
        }
    }
}
