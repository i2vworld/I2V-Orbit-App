package com.attendance.management.controller;

import com.attendance.management.dto.MobileLeaveApprovalDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileLeaveApprovalService;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mobile leave approval queue and review actions (FT0006). Identity comes only
 * from the bearer token; feature checks, tenant scoping and stage rules live in
 * MobileLeaveApprovalService.
 */
@RestController
@RequestMapping("/api/mobile/workspace/leaves")
@Validated
public class MobileLeaveApprovalController {

    private final MobileLeaveApprovalService leaveApprovalService;

    public MobileLeaveApprovalController(MobileLeaveApprovalService leaveApprovalService) {
        this.leaveApprovalService = leaveApprovalService;
    }

    @GetMapping("/approvals")
    public MobileLeaveApprovalDto.ApprovalPage approvals() {
        return leaveApprovalService.approvals(currentUsername());
    }

    @PostMapping("/{id}/approve")
    public MobileWorkspaceDto.MutationResult approve(
            @PathVariable @Size(max = 64) String id,
            @RequestBody(required = false) MobileLeaveApprovalDto.ReviewRequest request) {
        return leaveApprovalService.approve(
                currentUsername(), id, request == null ? null : request.remarks());
    }

    @PostMapping("/{id}/reject")
    public MobileWorkspaceDto.MutationResult reject(
            @PathVariable @Size(max = 64) String id,
            @RequestBody(required = false) MobileLeaveApprovalDto.ReviewRequest request) {
        return leaveApprovalService.reject(
                currentUsername(), id, request == null ? null : request.remarks());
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
