package com.organization.sso.roles;

import com.organization.sso.applications.ApplicationStatus;
import com.organization.sso.applications.SsoApplication;
import com.organization.sso.applications.SsoApplicationRepository;
import com.organization.sso.audit.AuditService;
import com.organization.sso.common.PageResponse;
import com.organization.sso.exceptions.BadRequestException;
import com.organization.sso.exceptions.ConflictException;
import com.organization.sso.exceptions.NotFoundException;
import com.organization.sso.roles.dto.ApplicationAccessRequest;
import com.organization.sso.roles.dto.AssignRoleRequest;
import com.organization.sso.roles.dto.CreateRoleRequest;
import com.organization.sso.roles.dto.RoleResponse;
import com.organization.sso.roles.dto.UpdateRoleRequest;
import com.organization.sso.security.UserAuthorityService;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class RoleService {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserApplicationAccessRepository applicationAccessRepository;
    private final SsoApplicationRepository applicationRepository;
    private final SsoUserRepository userRepository;
    private final UserAuthorityService authorityService;
    private final AuditService auditService;
    private final Clock clock;

    public RoleService(RoleRepository roleRepository,
                       PermissionRepository permissionRepository,
                       RolePermissionRepository rolePermissionRepository,
                       UserRoleRepository userRoleRepository,
                       UserApplicationAccessRepository applicationAccessRepository,
                       SsoApplicationRepository applicationRepository,
                       SsoUserRepository userRepository,
                       UserAuthorityService authorityService,
                       AuditService auditService,
                       Clock clock) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.userRoleRepository = userRoleRepository;
        this.applicationAccessRepository = applicationAccessRepository;
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
        this.authorityService = authorityService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public RoleResponse create(CreateRoleRequest request, AuditService.Actor actor) {
        String code = request.roleCode().trim().toUpperCase(Locale.ROOT);
        if (roleRepository.existsByRoleCodeIgnoreCase(code)) {
            throw new ConflictException("The role code is already in use.");
        }
        UUID applicationId = request.applicationId();
        if (request.roleType() == RoleType.APPLICATION) {
            if (applicationId == null) {
                throw new BadRequestException("An application is required for an application role.");
            }
            requireApplication(applicationId);
        } else if (applicationId != null) {
            throw new BadRequestException("Global roles must not be tied to an application.");
        }

        Role role = new Role();
        role.setRoleCode(code);
        role.setRoleName(request.roleName().trim());
        role.setDescription(trimToNull(request.description()));
        role.setRoleType(request.roleType());
        role.setApplicationId(applicationId);
        role.setSystemRole(false);
        role = roleRepository.save(role);
        replacePermissions(role, request.permissionCodes());
        auditService.success("ROLE_CREATED", actor.userId(), actor.username(), "ROLE",
                role.getId().toString(), null, Map.of("roleCode", code,
                        "permissions", request.permissionCodes() == null ? List.of() : request.permissionCodes()));
        return toResponse(role);
    }

    @Transactional
    public RoleResponse update(UUID roleId, UpdateRoleRequest request, AuditService.Actor actor) {
        Role role = findRole(roleId);
        role.setRoleName(request.roleName().trim());
        role.setDescription(trimToNull(request.description()));
        role = roleRepository.save(role);
        auditService.success("ROLE_UPDATED", actor.userId(), actor.username(), "ROLE",
                roleId.toString(), null, Map.of("roleCode", role.getRoleCode()));
        return toResponse(role);
    }

    @Transactional
    public RoleResponse replacePermissions(UUID roleId, List<String> permissionCodes,
                                           AuditService.Actor actor) {
        Role role = findRole(roleId);
        replacePermissions(role, permissionCodes);
        List<UUID> affectedUsers = userRoleRepository.findByRoleId(roleId).stream()
                .map(UserRole::getUserId)
                .toList();
        affectedUsers.forEach(authorityService::invalidate);
        auditService.success("ROLE_PERMISSIONS_UPDATED", actor.userId(), actor.username(), "ROLE",
                roleId.toString(), null, Map.of("roleCode", role.getRoleCode(),
                        "permissions", permissionCodes));
        return toResponse(role);
    }

    @Transactional(readOnly = true)
    public PageResponse<RoleResponse> list(String query, RoleType roleType, UUID applicationId,
                                           Pageable pageable) {
        Page<Role> page = roleRepository.search(query == null ? null : query.trim(),
                roleType, applicationId, pageable);
        return PageResponse.from(page, this::toResponse);
    }

    @Transactional(readOnly = true)
    public RoleResponse get(UUID roleId) {
        return toResponse(findRole(roleId));
    }

    @Transactional(readOnly = true)
    public List<RoleResponse> rolesForUser(UUID userId) {
        List<UserRole> assignments = userRoleRepository.findByUserId(userId);
        List<RoleResponse> result = new ArrayList<>();
        for (UserRole assignment : assignments) {
            roleRepository.findById(assignment.getRoleId()).ifPresent(role -> result.add(toResponse(role)));
        }
        return result;
    }

    @Transactional
    public List<RoleResponse> assignRole(UUID userId, AssignRoleRequest request,
                                         AuditService.Actor actor) {
        SsoUser user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found."));
        Role role = findRole(request.roleId());
        UUID assignmentApplicationId = role.getApplicationId() != null
                ? role.getApplicationId() : request.applicationId();
        if (role.getApplicationId() != null && request.applicationId() != null
                && !role.getApplicationId().equals(request.applicationId())) {
            throw new BadRequestException("The role belongs to a different application.");
        }
        if (assignmentApplicationId != null) {
            requireApplication(assignmentApplicationId);
        }
        if (!userRoleRepository.existsByUserIdAndRoleId(userId, role.getId())) {
            UserRole userRole = new UserRole();
            userRole.setUserId(userId);
            userRole.setRoleId(role.getId());
            userRole.setApplicationId(assignmentApplicationId);
            userRole.setAssignedBy(actor.userId());
            userRoleRepository.save(userRole);
        }
        if (assignmentApplicationId != null) {
            grantAccessInternal(userId, assignmentApplicationId, actor.userId());
        }
        authorityService.invalidate(userId);
        auditService.success("USER_ROLE_ASSIGNED", actor.userId(), actor.username(), "USER",
                userId.toString(), null, Map.of("roleCode", role.getRoleCode(),
                        "applicationId", assignmentApplicationId == null ? "" : assignmentApplicationId));
        return rolesForUser(userId);
    }

    @Transactional
    public void removeRole(UUID userId, UUID roleId, AuditService.Actor actor) {
        Role role = findRole(roleId);
        if (!userRoleRepository.existsByUserIdAndRoleId(userId, roleId)) {
            throw new NotFoundException("The user does not have this role.");
        }
        userRoleRepository.deleteByUserIdAndRoleId(userId, roleId);
        authorityService.invalidate(userId);
        auditService.success("USER_ROLE_REMOVED", actor.userId(), actor.username(), "USER",
                userId.toString(), null, Map.of("roleCode", role.getRoleCode()));
    }

    @Transactional
    public void updateApplicationAccess(UUID userId, ApplicationAccessRequest request,
                                        AuditService.Actor actor) {
        userRepository.findById(userId).orElseThrow(() -> new NotFoundException("User not found."));
        requireApplication(request.applicationId());
        UserApplicationAccess access = applicationAccessRepository
                .findByUserIdAndApplicationId(userId, request.applicationId())
                .orElseGet(() -> {
                    UserApplicationAccess created = new UserApplicationAccess();
                    created.setUserId(userId);
                    created.setApplicationId(request.applicationId());
                    return created;
                });
        access.setStatus(request.status());
        if (request.status() == GrantStatus.ACTIVE) {
            access.setGrantedAt(now());
            access.setGrantedBy(actor.userId());
            access.setRevokedAt(null);
        } else {
            access.setRevokedAt(now());
        }
        applicationAccessRepository.save(access);
        auditService.success(request.status() == GrantStatus.ACTIVE
                        ? "APPLICATION_ACCESS_GRANTED" : "APPLICATION_ACCESS_REVOKED",
                actor.userId(), actor.username(), "USER", userId.toString(), null,
                Map.of("applicationId", request.applicationId()));
    }

    public Role findRole(UUID roleId) {
        return roleRepository.findById(roleId)
                .orElseThrow(() -> new NotFoundException("Role not found."));
    }

    private void replacePermissions(Role role, List<String> permissionCodes) {
        List<Permission> permissions = new ArrayList<>();
        if (permissionCodes != null) {
            for (String code : permissionCodes) {
                Permission permission = permissionRepository.findByPermissionCodeIgnoreCase(code.trim())
                        .orElseThrow(() -> new NotFoundException("Permission not found: " + code));
                permissions.add(permission);
            }
        }
        rolePermissionRepository.deleteByRoleId(role.getId());
        for (Permission permission : permissions) {
            if (!rolePermissionRepository.existsByRoleIdAndPermissionId(role.getId(), permission.getId())) {
                rolePermissionRepository.save(new RolePermission(role.getId(), permission.getId()));
            }
        }
    }

    private RoleResponse toResponse(Role role) {
        List<String> permissionCodes = new ArrayList<>();
        for (RolePermission mapping : rolePermissionRepository.findByRoleId(role.getId())) {
            permissionRepository.findById(mapping.getPermissionId())
                    .ifPresent(permission -> permissionCodes.add(permission.getPermissionCode()));
        }
        permissionCodes.sort(String::compareTo);
        return new RoleResponse(
                role.getId(),
                role.getRoleCode(),
                role.getRoleName(),
                role.getDescription(),
                role.getRoleType(),
                role.getApplicationId(),
                role.isSystemRole(),
                permissionCodes,
                role.getCreatedAt(),
                role.getUpdatedAt());
    }

    private void requireApplication(UUID applicationId) {
        SsoApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new NotFoundException("Application not found."));
        if (application.getStatus() != ApplicationStatus.ACTIVE) {
            throw new BadRequestException("The application is inactive.");
        }
    }

    private void grantAccessInternal(UUID userId, UUID applicationId, UUID actorId) {
        UserApplicationAccess access = applicationAccessRepository
                .findByUserIdAndApplicationId(userId, applicationId)
                .orElseGet(() -> {
                    UserApplicationAccess created = new UserApplicationAccess();
                    created.setUserId(userId);
                    created.setApplicationId(applicationId);
                    return created;
                });
        access.setStatus(GrantStatus.ACTIVE);
        access.setGrantedAt(now());
        access.setGrantedBy(actorId);
        access.setRevokedAt(null);
        applicationAccessRepository.save(access);
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
