package com.attendance.management.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the React entry point for client-side routes when the frontend is
 * packaged into the Spring Boot JAR. SSO pages live under /sso so /login can
 * remain the GroundOps React login page.
 */
@Controller
public class SpaForwardController {

    @GetMapping({
            "/",
            "/login",
            "/callback",
            "/auth/callback",
            "/attendance",
            "/attendance/**",
            "/expense",
            "/hr-supplies",
            "/activities",
            "/demo",
            "/map",
            "/admin",
            "/admin/**"
    })
    public String forwardToFrontend() {
        return "forward:/index.html";
    }
}
