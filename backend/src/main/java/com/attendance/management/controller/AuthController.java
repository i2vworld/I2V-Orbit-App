package com.attendance.management.controller;

import com.attendance.management.dto.CurrentEmployeeDto;
import com.attendance.management.dto.LoginRequest;
import com.attendance.management.dto.LoginUserDto;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.AuthenticationService;
import com.attendance.management.service.EmployeeAvatarService;
import com.attendance.management.service.RoleFeatureService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationService authenticationService;
    private final EmployeeAvatarService employeeAvatarService;
    private final RoleFeatureService roleFeatureService;

    public AuthController(AuthenticationService authenticationService,
                          EmployeeAvatarService employeeAvatarService,
                          RoleFeatureService roleFeatureService) {
        this.authenticationService = authenticationService;
        this.employeeAvatarService = employeeAvatarService;
        this.roleFeatureService = roleFeatureService;
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in with an active employee account", security = {})
    @SecurityRequirements
    public ResponseEntity<LoginUserDto> login(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(authenticationService.login(request));
    }

    @PostMapping("/mobile/login")
    @Operation(summary = "Sign in from the I2V Orbit mobile app", security = {})
    @SecurityRequirements
    public ResponseEntity<LoginUserDto> mobileLogin(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(authenticationService.loginMobile(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Get the signed-in employee profile")
    public ResponseEntity<CurrentEmployeeDto> me(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof WorkspaceAccess access)
                || access.username() == null || access.username().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        CurrentEmployeeDto profile = authenticationService.currentEmployee(access.username());
        if (profile == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(profile);
    }

    @GetMapping("/features")
    @Operation(summary = "Get active feature permissions for the signed-in employee's role")
    public ResponseEntity<List<String>> features(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof WorkspaceAccess access)
                || access.username() == null || access.username().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        List<String> features = roleFeatureService.activeFeatureAliases(access.username())
                .stream()
                .sorted()
                .toList();
        return ResponseEntity.ok(features);
    }

    @GetMapping("/avatar")
    @Operation(summary = "Get the signed-in employee's profile photo")
    public ResponseEntity<byte[]> avatar(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof WorkspaceAccess access)
                || access.username() == null || access.username().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        EmployeeAvatarService.AvatarImage image = employeeAvatarService.loadAvatarImage(access.username());
        if (image == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)).cachePrivate())
                .body(image.bytes());
    }
}
