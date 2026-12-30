package com.attendance.management.controller;

import com.attendance.management.dto.MobileActivityHistoryDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileActivityHistoryService;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Current-user activity history (FT0028). The POST create endpoint stays in
 * MobileWorkspaceController; these GET mappings add the history list/detail.
 */
@RestController
@RequestMapping("/api/mobile/workspace/activities")
@Validated
public class MobileActivityHistoryController {

    private final MobileActivityHistoryService activityHistoryService;

    public MobileActivityHistoryController(MobileActivityHistoryService activityHistoryService) {
        this.activityHistoryService = activityHistoryService;
    }

    @GetMapping
    public MobileActivityHistoryDto.ActivityHistoryPage activities(
            @RequestParam(required = false) @Size(max = 160) String search,
            @RequestParam(defaultValue = "50") int limit) {
        return activityHistoryService.activities(currentUsername(), search, limit);
    }

    @GetMapping("/{id}")
    public MobileActivityHistoryDto.ActivityHistoryRow activity(@PathVariable @Size(max = 64) String id) {
        return activityHistoryService.activity(currentUsername(), id);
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
