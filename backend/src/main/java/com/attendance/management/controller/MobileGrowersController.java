package com.attendance.management.controller;

import com.attendance.management.dto.MobileGrowersDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileGrowersService;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mobile Growers directory (FT0007). Identity comes only from the bearer
 * token; tenant and workspace scoping live in MobileGrowersService.
 */
@RestController
@RequestMapping("/api/mobile")
@Validated
public class MobileGrowersController {

    private final MobileGrowersService growersService;

    public MobileGrowersController(MobileGrowersService growersService) {
        this.growersService = growersService;
    }

    @GetMapping("/growers")
    public MobileGrowersDto.GrowerPage growers(
            @RequestParam(required = false) @Size(max = 160) String search,
            @RequestParam(defaultValue = "100") int limit) {
        return growersService.growers(currentUsername(), search, limit);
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
