package com.attendance.management.controller;

import com.attendance.management.dto.RolePermissionSaveRequest;
import com.attendance.management.dto.RolePermissionsDto;
import com.attendance.management.dto.TenantDto;
import com.attendance.management.dto.UserPermissionsAuditDto;
import com.attendance.management.service.RbacService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Tenant, role-feature and user-permission APIs for the Admin workspace. */
@RestController
@RequestMapping("/api/admin")
@Validated
public class AdminRbacController {

    private final RbacService rbacService;

    public AdminRbacController(RbacService rbacService) {
        this.rbacService = rbacService;
    }

    @GetMapping("/tenants")
    public List<TenantDto> tenants() {
        return rbacService.tenants();
    }

    @GetMapping("/roles/{roleId}/features")
    public RolePermissionsDto roleFeatures(
            @PathVariable @NotBlank String roleId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String moduleId) {
        return rbacService.rolePermissions(roleId, search, moduleId);
    }

    @PutMapping("/roles/{roleId}/features")
    public RolePermissionsDto saveRoleFeatures(
            @PathVariable @NotBlank String roleId,
            @RequestBody RolePermissionSaveRequest request) {
        return rbacService.saveRolePermissions(roleId, request);
    }

    @GetMapping("/users/{username}/features")
    public UserPermissionsAuditDto userFeatures(@PathVariable @NotBlank String username) {
        return rbacService.userPermissions(username);
    }
}
