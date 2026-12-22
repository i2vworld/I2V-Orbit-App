package com.attendance.management.controller;

import com.attendance.management.dto.AdminUserDto;
import com.attendance.management.dto.BrandDto;
import com.attendance.management.dto.CatalogRowDto;
import com.attendance.management.dto.UserRoleDto;
import com.attendance.management.service.AdminCatalogService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Read-only GET endpoints for the Admin catalog tabs (Products, Lookups and
 * Geo) over dbo.Brand, dbo.LookupCategory, dbo.Lookup and dbo.L2-L5.
 */
@RestController
@RequestMapping("/api/admin")
@Validated
public class AdminCatalogController {

    private final AdminCatalogService adminCatalogService;

    public AdminCatalogController(AdminCatalogService adminCatalogService) {
        this.adminCatalogService = adminCatalogService;
    }

    @GetMapping("/brands")
    public List<BrandDto> brands() {
        return adminCatalogService.brands();
    }

    @GetMapping("/product-categories")
    public List<String> productCategories() {
        return adminCatalogService.productCategories();
    }

    @GetMapping("/lookup-categories")
    public List<CatalogRowDto> lookupCategories() {
        return adminCatalogService.lookupCategories();
    }

    @GetMapping("/lookup-items")
    public List<CatalogRowDto> lookupItems() {
        return adminCatalogService.lookupItems();
    }

    @GetMapping("/users")
    public List<AdminUserDto> users() {
        return adminCatalogService.adminUsers();
    }

    @GetMapping("/user-roles")
    public List<UserRoleDto> userRoles() {
        return adminCatalogService.userRoles();
    }

    @GetMapping("/roles")
    public List<com.attendance.management.dto.RoleDto> roles() {
        return adminCatalogService.roles();
    }

    @GetMapping("/modules")
    public List<CatalogRowDto> modules() {
        return adminCatalogService.modules();
    }

    @GetMapping("/features")
    public List<CatalogRowDto> features() {
        return adminCatalogService.features();
    }

    @GetMapping("/geo")
    public List<CatalogRowDto> geo(@RequestParam String level) {
        return adminCatalogService.geo(level);
    }
}
