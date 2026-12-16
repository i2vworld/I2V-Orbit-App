package com.attendance.management.controller;

import com.attendance.management.dto.LoginRequest;
import com.attendance.management.dto.LoginUserDto;
import com.attendance.management.dto.UserProfileDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.AuthenticationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationService authenticationService;

    public AuthController(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in with an active Admin account", security = {})
    @SecurityRequirements
    public ResponseEntity<LoginUserDto> login(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(authenticationService.login(request));
    }

    @PostMapping("/mobile/login")
    @Operation(summary = "Sign in from the GroundOps mobile app", security = {})
    @SecurityRequirements
    public ResponseEntity<LoginUserDto> mobileLogin(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(authenticationService.loginMobile(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Get the signed-in user's profile")
    public ResponseEntity<UserProfileDto> me() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication == null ? null : authentication.getPrincipal();
        if (!(principal instanceof WorkspaceAccess access) || access.username() == null) {
            throw new InvalidCredentialsException();
        }
        return ResponseEntity.ok(authenticationService.profile(access.username()));
    }
}
