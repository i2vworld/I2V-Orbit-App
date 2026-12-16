package com.attendance.management.controller;

import com.attendance.management.dto.MobileActivityCatalogDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileActivityCatalogService;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Mobile Add Activity selection endpoints. Identity comes from the bearer token;
 * the Add Activity feature and tenant scope are enforced in the service.
 */
@RestController
@RequestMapping("/api/mobile/activities")
@Validated
public class MobileActivityCatalogController {

    private final MobileActivityCatalogService catalogService;

    public MobileActivityCatalogController(MobileActivityCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/categories")
    public List<MobileActivityCatalogDto.Category> categories(
            @RequestParam(required = false) @Size(max = 160) String search) {
        return catalogService.categories(currentUsername(), search);
    }

    @GetMapping("/categories/{categoryId}/items")
    public List<MobileActivityCatalogDto.Item> items(
            @PathVariable @Size(max = 40) String categoryId,
            @RequestParam(required = false) @Size(max = 160) String search) {
        return catalogService.items(currentUsername(), categoryId, search);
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