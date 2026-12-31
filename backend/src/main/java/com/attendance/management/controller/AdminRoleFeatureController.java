package com.attendance.management.controller;

import com.attendance.management.dto.AdminRoleFeatureDtos.Catalog;
import com.attendance.management.dto.AdminRoleFeatureDtos.RoleState;
import com.attendance.management.dto.AdminRoleFeatureDtos.SaveRequest;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.RoleFeatureService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin Role features, stored in the shared dbo.RoleFeatureMapping table. */
@RestController
@RequestMapping("/api/admin/role-features")
public class AdminRoleFeatureController {

    private final RoleFeatureService roleFeatureService;

    public AdminRoleFeatureController(RoleFeatureService roleFeatureService) {
        this.roleFeatureService = roleFeatureService;
    }

    @GetMapping
    public Catalog catalog() {
        return roleFeatureService.catalog();
    }

    @GetMapping("/{roleId}")
    public RoleState roleState(@PathVariable String roleId) {
        return roleFeatureService.roleState(roleId);
    }

    @PutMapping("/{roleId}")
    public RoleState save(@PathVariable String roleId,
                          @RequestBody(required = false) SaveRequest request,
                          Authentication authentication) {
        return roleFeatureService.save(roleId, request, actor(authentication));
    }

    private static String actor(Authentication authentication) {
        if (authentication != null
                && authentication.getPrincipal() instanceof WorkspaceAccess access) {
            return access.username();
        }
        return "Admin";
    }
}
