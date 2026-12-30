package com.attendance.management.controller;

import com.attendance.management.dto.ExpenseWindowDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.ExpenseWindowSettingsService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin endpoints for the configurable expense add/edit window. Persistence
 * lives in the existing LookupCategory / Lookup tables; the Admin role check
 * is enforced by BearerTokenInterceptor for /api/admin/**.
 */
@RestController
@RequestMapping("/api/admin")
@Validated
public class AdminExpenseWindowController {

    private final ExpenseWindowSettingsService service;

    public AdminExpenseWindowController(ExpenseWindowSettingsService service) {
        this.service = service;
    }

    @GetMapping("/expense-window")
    public ExpenseWindowDto.Settings expenseWindow() {
        return service.adminSettings(currentUsername());
    }

    @PutMapping("/expense-window")
    public ExpenseWindowDto.Settings updateExpenseWindow(
            @RequestBody(required = false) ExpenseWindowDto.UpdateRequest request) {
        return service.update(currentUsername(), request);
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
