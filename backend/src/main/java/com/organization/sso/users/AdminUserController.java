package com.organization.sso.users;

import com.organization.sso.applications.ApplicationStatus;
import com.organization.sso.common.PageResponse;
import com.organization.sso.common.Pagination;
import com.organization.sso.roles.RoleService;
import com.organization.sso.roles.UserApplicationAccessRepository;
import com.organization.sso.roles.dto.ApplicationAccessRequest;
import com.organization.sso.roles.dto.AssignRoleRequest;
import com.organization.sso.roles.dto.RoleResponse;
import com.organization.sso.security.CurrentUser;
import com.organization.sso.users.dto.CreateUserRequest;
import com.organization.sso.users.dto.TemporaryPasswordResponse;
import com.organization.sso.users.dto.UpdateUserRequest;
import com.organization.sso.users.dto.UserResponse;
import com.organization.sso.users.dto.UserStatusRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class AdminUserController {

    private final UserService userService;
    private final RoleService roleService;
    private final CurrentUser currentUser;

    public AdminUserController(UserService userService, RoleService roleService, CurrentUser currentUser) {
        this.userService = userService;
        this.roleService = roleService;
        this.currentUser = currentUser;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SSO_USER_CREATE')")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userService.create(request, currentUser.actor()));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SSO_USER_VIEW')")
    public PageResponse<UserResponse> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return userService.list(query, status, Pagination.pageable(page, size, 200, "createdAt"));
    }

    @GetMapping("/{userId}")
    @PreAuthorize("hasAuthority('SSO_USER_VIEW')")
    public UserResponse get(@PathVariable UUID userId) {
        return userService.get(userId);
    }

    @PutMapping("/{userId}")
    @PreAuthorize("hasAuthority('SSO_USER_UPDATE')")
    public UserResponse update(@PathVariable UUID userId,
                               @Valid @RequestBody UpdateUserRequest request) {
        return userService.update(userId, request, currentUser.actor());
    }

    @PatchMapping("/{userId}/status")
    @PreAuthorize("hasAuthority('SSO_USER_DEACTIVATE')")
    public UserResponse changeStatus(@PathVariable UUID userId,
                                     @Valid @RequestBody UserStatusRequest request,
                                     HttpServletRequest httpRequest) {
        return userService.changeStatus(userId, request.status(), currentUser.actor(), httpRequest);
    }

    @PostMapping("/{userId}/reset-password")
    @PreAuthorize("hasAuthority('SSO_USER_RESET_PASSWORD')")
    public TemporaryPasswordResponse resetPassword(@PathVariable UUID userId,
                                                   HttpServletRequest httpRequest) {
        return userService.resetPassword(userId, currentUser.actor(), httpRequest);
    }

    @GetMapping("/{userId}/roles")
    @PreAuthorize("hasAuthority('SSO_ROLE_VIEW')")
    public List<RoleResponse> roles(@PathVariable UUID userId) {
        return roleService.rolesForUser(userId);
    }

    @PostMapping("/{userId}/roles")
    @PreAuthorize("hasAuthority('SSO_ROLE_ASSIGN')")
    public List<RoleResponse> assignRole(@PathVariable UUID userId,
                                         @Valid @RequestBody AssignRoleRequest request) {
        return roleService.assignRole(userId, request, currentUser.actor());
    }

    @DeleteMapping("/{userId}/roles/{roleId}")
    @PreAuthorize("hasAuthority('SSO_ROLE_ASSIGN')")
    public ResponseEntity<Void> removeRole(@PathVariable UUID userId, @PathVariable UUID roleId) {
        roleService.removeRole(userId, roleId, currentUser.actor());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{userId}/application-access")
    @PreAuthorize("hasAuthority('SSO_ROLE_ASSIGN')")
    public ResponseEntity<Void> updateApplicationAccess(
            @PathVariable UUID userId,
            @Valid @RequestBody ApplicationAccessRequest request) {
        roleService.updateApplicationAccess(userId, request, currentUser.actor());
        return ResponseEntity.noContent().build();
    }
}
