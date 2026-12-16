package com.attendance.management.controller;

import com.attendance.management.dto.MobileChangePasswordRequest;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileProfileService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Authenticated mobile account actions. */
@RestController
@RequestMapping("/api/mobile/profile")
public class MobileProfileController {

    private final MobileProfileService profileService;

    public MobileProfileController(MobileProfileService profileService) {
        this.profileService = profileService;
    }

    @PostMapping("/change-password")
    public Map<String, Object> changePassword(
            @RequestBody MobileChangePasswordRequest request) {
        profileService.changePassword(currentUsername(), request);
        return Map.of("saved", true);
    }

    private static String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication == null ? null : authentication.getPrincipal();
        if (!(principal instanceof WorkspaceAccess access) || access.username() == null) {
            throw new InvalidCredentialsException();
        }
        return access.username();
    }
}
