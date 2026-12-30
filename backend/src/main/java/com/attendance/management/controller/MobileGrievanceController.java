package com.attendance.management.controller;

import com.attendance.management.dto.MobileGrievanceDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileGrievanceService;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mobile grievance endpoints (FT0100). Identity comes only from the bearer
 * token; feature checks, tenant scoping and validation live in
 * MobileGrievanceService.
 */
@RestController
@RequestMapping("/api/mobile/workspace/grievances")
@Validated
public class MobileGrievanceController {

    private final MobileGrievanceService grievanceService;

    public MobileGrievanceController(MobileGrievanceService grievanceService) {
        this.grievanceService = grievanceService;
    }

    @GetMapping
    public MobileGrievanceDto.GrievancePage grievances(
            @RequestParam(required = false) @Size(max = 16) String status) {
        return grievanceService.grievances(currentUsername(), status);
    }

    @PostMapping
    public MobileWorkspaceDto.MutationResult create(
            @RequestBody(required = false) MobileGrievanceDto.GrievanceCreateRequest request) {
        return grievanceService.create(currentUsername(), request);
    }

    @GetMapping("/{id}")
    public MobileGrievanceDto.GrievanceRow grievance(@PathVariable @Size(max = 64) String id) {
        return grievanceService.grievance(currentUsername(), id);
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
