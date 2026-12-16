package com.attendance.management.controller;

import com.attendance.management.dto.MobileDirectoryItemDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileDirectoryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Current-user dealer/farmer read-only directories for the mobile drawer. */
@RestController
@RequestMapping("/api/mobile")
@Validated
public class MobileDirectoryController {

    private final MobileDirectoryService directoryService;

    public MobileDirectoryController(MobileDirectoryService directoryService) {
        this.directoryService = directoryService;
    }

    @GetMapping("/dealers")
    public PageResponse<MobileDirectoryItemDto> dealers(
            @RequestParam(required = false) @Size(max = 100) String search,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
        return directoryService.dealers(currentUsername(), search, page, size);
    }

    @GetMapping("/farmers")
    public PageResponse<MobileDirectoryItemDto> farmers(
            @RequestParam(required = false) @Size(max = 100) String search,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
        return directoryService.farmers(currentUsername(), search, page, size);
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
