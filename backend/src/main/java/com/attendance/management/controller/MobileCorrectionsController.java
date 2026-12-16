package com.attendance.management.controller;

import com.attendance.management.dto.CorrectionPageResponse;
import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.CorrectionService;
import com.attendance.management.service.RbacService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Feature-gated mobile view of the authenticated user's correction scope. */
@RestController
@RequestMapping("/api/mobile/attendance")
@Validated
public class MobileCorrectionsController {

    private static final String FEATURE_ID = "FT0036";

    private final CorrectionService correctionService;
    private final RbacService rbacService;

    public MobileCorrectionsController(
            CorrectionService correctionService,
            RbacService rbacService) {
        this.correctionService = correctionService;
        this.rbacService = rbacService;
    }

    @GetMapping("/corrections")
    public CorrectionPageResponse corrections(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "100") @Min(1) @Max(200) int size) {
        String username = currentUsername();
        EffectivePermissionsDto permissions = rbacService.effectivePermissions(username);
        boolean allowed = permissions.permissions() != null
                && permissions.permissions().stream()
                        .filter(feature -> feature.granted())
                        .anyMatch(feature -> FEATURE_ID.equalsIgnoreCase(feature.featureId()));
        if (!allowed) {
            throw new ForbiddenException(
                    "Attendance correction is not enabled for this account.");
        }
        return correctionService.getCorrections(
                null, null, null, null, null, null, null, null, page, size);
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
