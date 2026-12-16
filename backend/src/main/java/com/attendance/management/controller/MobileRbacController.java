package com.attendance.management.controller;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileFeatureCatalogDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.RbacService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only RBAC endpoints for the authenticated mobile user. */
@RestController
@RequestMapping("/api/mobile")
public class MobileRbacController {

    private final RbacService rbacService;

    public MobileRbacController(RbacService rbacService) {
        this.rbacService = rbacService;
    }

    @GetMapping("/permissions")
    public EffectivePermissionsDto permissions() {
        return rbacService.effectivePermissions(currentUsername());
    }

    @GetMapping("/features")
    public MobileFeatureCatalogDto features(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String moduleId) {
        return rbacService.featureCatalog(currentUsername(), search, moduleId);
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
