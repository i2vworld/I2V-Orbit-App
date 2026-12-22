package com.attendance.management.controller;

import com.attendance.management.dto.LoginUserDto;
import com.attendance.management.dto.SsoExchangeRequest;
import com.attendance.management.service.SsoLoginService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Browser callback exchange for the GroundOps website SSO login. */
@RestController
@RequestMapping("/api/auth/sso")
public class SsoLoginController {

    private final SsoLoginService ssoLoginService;

    public SsoLoginController(SsoLoginService ssoLoginService) {
        this.ssoLoginService = ssoLoginService;
    }

    @PostMapping("/exchange")
    @Operation(summary = "Exchange an SSO authorization code for an I2V Orbit session", security = {})
    @SecurityRequirements
    public ResponseEntity<LoginUserDto> exchange(@RequestBody SsoExchangeRequest request) {
        return ResponseEntity.ok(ssoLoginService.exchange(request));
    }
}
