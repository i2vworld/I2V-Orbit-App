package com.organization.sso.roles;

import com.organization.sso.common.PageResponse;
import com.organization.sso.common.Pagination;
import com.organization.sso.roles.dto.CreateRoleRequest;
import com.organization.sso.roles.dto.RolePermissionsRequest;
import com.organization.sso.roles.dto.RoleResponse;
import com.organization.sso.roles.dto.UpdateRoleRequest;
import com.organization.sso.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class AdminRoleController {

    private final RoleService roleService;
    private final PermissionRepository permissionRepository;
    private final CurrentUser currentUser;

    public AdminRoleController(RoleService roleService,
                               PermissionRepository permissionRepository,
                               CurrentUser currentUser) {
        this.roleService = roleService;
        this.permissionRepository = permissionRepository;
        this.currentUser = currentUser;
    }

    @PostMapping("/roles")
    @PreAuthorize("hasAuthority('SSO_ROLE_CREATE')")
    public ResponseEntity<RoleResponse> create(@Valid @RequestBody CreateRoleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(roleService.create(request, currentUser.actor()));
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('SSO_ROLE_VIEW')")
    public PageResponse<RoleResponse> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) RoleType roleType,
            @RequestParam(required = false) UUID applicationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return roleService.list(query, roleType, applicationId,
                Pagination.pageable(page, size, 200, "createdAt"));
    }

    @GetMapping("/roles/{roleId}")
    @PreAuthorize("hasAuthority('SSO_ROLE_VIEW')")
    public RoleResponse get(@PathVariable UUID roleId) {
        return roleService.get(roleId);
    }

    @PutMapping("/roles/{roleId}")
    @PreAuthorize("hasAuthority('SSO_ROLE_UPDATE')")
    public RoleResponse update(@PathVariable UUID roleId,
                               @Valid @RequestBody UpdateRoleRequest request) {
        return roleService.update(roleId, request, currentUser.actor());
    }

    @PostMapping("/roles/{roleId}/permissions")
    @PreAuthorize("hasAuthority('SSO_ROLE_UPDATE')")
    public RoleResponse replacePermissions(@PathVariable UUID roleId,
                                           @Valid @RequestBody RolePermissionsRequest request) {
        return roleService.replacePermissions(roleId, request.permissionCodes(), currentUser.actor());
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('SSO_ROLE_VIEW')")
    public PageResponse<PermissionResponse> permissions(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) UUID applicationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return PageResponse.from(permissionRepository.search(query, applicationId,
                        Pagination.pageable(page, size, 500, "permissionCode")),
                permission -> new PermissionResponse(permission.getId(), permission.getPermissionCode(),
                        permission.getPermissionName(), permission.getDescription(),
                        permission.getApplicationId()));
    }

    public record PermissionResponse(UUID id, String permissionCode, String permissionName,
                                     String description, UUID applicationId) {
    }
}
