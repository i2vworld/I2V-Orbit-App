package com.attendance.management.controller;

import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileWorkspaceService;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Mobile feature workspace endpoints. Identity comes only from the bearer
 * token; feature checks and employee scoping live in MobileWorkspaceService.
 */
@RestController
@RequestMapping("/api/mobile/workspace")
@Validated
public class MobileWorkspaceController {

    private final MobileWorkspaceService workspaceService;

    public MobileWorkspaceController(MobileWorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    @GetMapping("/demos")
    public MobileWorkspaceDto.DemoPage demos(
            @RequestParam(defaultValue = "CP") @Size(max = 8) String source,
            @RequestParam(required = false) @Size(max = 160) String search) {
        return workspaceService.demos(currentUsername(), source, search);
    }

    @PostMapping("/demos")
    public MobileWorkspaceDto.MutationResult createDemo(
            @RequestBody(required = false) MobileWorkspaceDto.DemoCreateRequest request) {
        return workspaceService.createDemo(currentUsername(), request);
    }

    @GetMapping("/expenses")
    public MobileWorkspaceDto.ExpensePage expenses(
            @RequestParam(defaultValue = "submitted") @Size(max = 16) String tab) {
        return workspaceService.expenses(currentUsername(), tab);
    }

    @GetMapping("/expenses/options")
    public List<MobileWorkspaceDto.ExpenseTypeOption> expenseOptions() {
        return workspaceService.expenseOptions(currentUsername());
    }

    @PostMapping("/expenses")
    public MobileWorkspaceDto.MutationResult createExpense(
            @RequestBody(required = false) MobileWorkspaceDto.ExpenseCreateRequest request) {
        return workspaceService.createExpense(currentUsername(), request);
    }

    @PostMapping("/activities")
    public MobileWorkspaceDto.MutationResult createActivity(
            @RequestBody(required = false) MobileWorkspaceDto.ActivityCreateRequest request) {
        return workspaceService.createActivity(currentUsername(), request);
    }

    @PostMapping("/leaves")
    public MobileWorkspaceDto.MutationResult createLeave(
            @RequestBody(required = false) MobileWorkspaceDto.LeaveCreateRequest request) {
        return workspaceService.createLeave(currentUsername(), request);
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