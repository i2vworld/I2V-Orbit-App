package com.organization.sso.users;

import com.organization.sso.applications.SsoApplication;
import com.organization.sso.applications.SsoApplicationRepository;
import com.organization.sso.audit.AuditService;
import com.organization.sso.common.PageResponse;
import com.organization.sso.config.SsoProperties;
import com.organization.sso.exceptions.BadRequestException;
import com.organization.sso.exceptions.ConflictException;
import com.organization.sso.exceptions.NotFoundException;
import com.organization.sso.password.PasswordPolicyService;
import com.organization.sso.password.PasswordService;
import com.organization.sso.roles.Role;
import com.organization.sso.roles.RoleRepository;
import com.organization.sso.roles.UserApplicationAccess;
import com.organization.sso.roles.UserApplicationAccessRepository;
import com.organization.sso.roles.UserRole;
import com.organization.sso.roles.UserRoleRepository;
import com.organization.sso.security.UserAuthorityService;
import com.organization.sso.sessions.SsoSessionService;
import com.organization.sso.tokens.AuthorizationRevocationService;
import com.organization.sso.tokens.RefreshTokenService;
import com.organization.sso.users.dto.CreateUserRequest;
import com.organization.sso.users.dto.TemporaryPasswordResponse;
import com.organization.sso.users.dto.UpdateUserRequest;
import com.organization.sso.users.dto.UserResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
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
public class UserService {

    private final SsoUserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final UserApplicationAccessRepository applicationAccessRepository;
    private final SsoApplicationRepository applicationRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicyService passwordPolicyService;
    private final PasswordService passwordService;
    private final UserAuthorityService authorityService;
    private final SsoSessionService sessionService;
    private final RefreshTokenService refreshTokenService;
    private final AuthorizationRevocationService authorizationRevocationService;
    private final AuditService auditService;
    private final SsoProperties properties;
    private final Clock clock;

    public UserService(SsoUserRepository userRepository,
                       UserCredentialRepository credentialRepository,
                       UserRoleRepository userRoleRepository,
                       RoleRepository roleRepository,
                       UserApplicationAccessRepository applicationAccessRepository,
                       SsoApplicationRepository applicationRepository,
                       PasswordEncoder passwordEncoder,
                       PasswordPolicyService passwordPolicyService,
                       PasswordService passwordService,
                       UserAuthorityService authorityService,
                       SsoSessionService sessionService,
                       RefreshTokenService refreshTokenService,
                       AuthorizationRevocationService authorizationRevocationService,
                       AuditService auditService,
                       SsoProperties properties,
                       Clock clock) {
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.userRoleRepository = userRoleRepository;
        this.roleRepository = roleRepository;
        this.applicationAccessRepository = applicationAccessRepository;
        this.applicationRepository = applicationRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyService = passwordPolicyService;
        this.passwordService = passwordService;
        this.authorityService = authorityService;
        this.sessionService = sessionService;
        this.refreshTokenService = refreshTokenService;
        this.authorizationRevocationService = authorizationRevocationService;
        this.auditService = auditService;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public UserResponse create(CreateUserRequest request, AuditService.Actor actor) {
        String username = normalizeUsername(request.username());
        String email = normalizeEmail(request.email());
        String mobile = trimToNull(request.mobileNumber());
        ensureUniqueUsername(username, null);
        ensureUniqueEmail(email, null);
        ensureUniqueMobile(mobile, null);
        ensureUniqueEmployeeCode(trimToNull(request.employeeCode()), null);

        SsoUser user = new SsoUser();
        user.setUsername(username);
        user.setEmail(email);
        user.setMobileNumber(mobile);
        user.setFirstName(trimToNull(request.firstName()));
        user.setLastName(trimToNull(request.lastName()));
        user.setDisplayName(resolveDisplayName(request.displayName(), request.firstName(),
                request.lastName(), username));
        user.setEmployeeCode(trimToNull(request.employeeCode()));
        user.setDepartment(trimToNull(request.department()));
        user.setDesignation(trimToNull(request.designation()));
        user.setStatus(request.status() != null ? request.status()
                : (isBlank(request.temporaryPassword()) ? AccountStatus.PENDING_ACTIVATION : AccountStatus.ACTIVE));
        user.setAccountLocked(user.getStatus() == AccountStatus.LOCKED);
        user.setPasswordResetRequired(isBlank(request.temporaryPassword()));
        user.setMfaEnabled(false);
        user = userRepository.save(user);

        UserCredential credential = new UserCredential();
        credential.setUserId(user.getId());
        credential.setMustChangePassword(true);
        if (!isBlank(request.temporaryPassword())) {
            passwordPolicyService.validate(user, request.temporaryPassword());
            credential.setPasswordHash(passwordEncoder.encode(request.temporaryPassword()));
            credential.setPasswordAlgorithm("argon2id");
            credential.setPasswordChangedAt(now());
            credential.setMustChangePassword(true);
        }
        credentialRepository.save(credential);
        assignDefaultRole(user, actor);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("username", username);
        details.put("status", user.getStatus());
        details.put("roles", List.of("EMPLOYEE"));
        auditService.success("USER_CREATED", actor.userId(), actor.username(), "USER",
                user.getId().toString(), null, details);
        return toResponse(user);
    }

    @Transactional
    public UserResponse update(UUID userId, UpdateUserRequest request, AuditService.Actor actor) {
        SsoUser user = findUser(userId);
        List<String> changes = new ArrayList<>();

        if (request.username() != null) {
            String username = normalizeUsername(request.username());
            if (!username.equalsIgnoreCase(user.getUsername())) {
                ensureUniqueUsername(username, user.getId());
                user.setUsername(username);
                changes.add("username");
            }
        }
        if (request.email() != null) {
            String email = normalizeEmail(request.email());
            if (!equalsIgnoreCase(email, user.getEmail())) {
                ensureUniqueEmail(email, user.getId());
                user.setEmail(email);
                changes.add("email");
            }
        }
        if (request.mobileNumber() != null) {
            String mobile = trimToNull(request.mobileNumber());
            if (!equalsIgnoreCase(mobile, user.getMobileNumber())) {
                ensureUniqueMobile(mobile, user.getId());
                user.setMobileNumber(mobile);
                changes.add("mobileNumber");
            }
        }
        if (request.employeeCode() != null) {
            String code = trimToNull(request.employeeCode());
            if (!equalsIgnoreCase(code, user.getEmployeeCode())) {
                ensureUniqueEmployeeCode(code, user.getId());
                user.setEmployeeCode(code);
                changes.add("employeeCode");
            }
        }
        if (request.firstName() != null) {
            user.setFirstName(trimToNull(request.firstName()));
            changes.add("firstName");
        }
        if (request.lastName() != null) {
            user.setLastName(trimToNull(request.lastName()));
            changes.add("lastName");
        }
        if (request.displayName() != null) {
            user.setDisplayName(trimToNull(request.displayName()));
            changes.add("displayName");
        }
        if (request.department() != null) {
            user.setDepartment(trimToNull(request.department()));
            changes.add("department");
        }
        if (request.designation() != null) {
            user.setDesignation(trimToNull(request.designation()));
            changes.add("designation");
        }
        if (user.getDisplayName() == null || user.getDisplayName().isBlank()) {
            user.setDisplayName(resolveDisplayName(null, user.getFirstName(), user.getLastName(),
                    user.getUsername()));
        }
        user = userRepository.save(user);
        authorityService.invalidate(userId);
        auditService.success("USER_UPDATED", actor.userId(), actor.username(), "USER",
                userId.toString(), null, Map.of("changedFields", changes));
        return toResponse(user);
    }

    @Transactional
    public UserResponse changeStatus(UUID userId, AccountStatus status, AuditService.Actor actor,
                                     HttpServletRequest request) {
        SsoUser user = findUser(userId);
        if (actor.userId() != null && actor.userId().equals(userId) && status != AccountStatus.ACTIVE) {
            throw new BadRequestException("SELF_LOCKOUT", "You cannot deactivate or lock your own account.");
        }
        AccountStatus previous = user.getStatus();
        user.setStatus(status);
        user.setAccountLocked(status == AccountStatus.LOCKED);
        if (status == AccountStatus.ACTIVE) {
            user.setPasswordResetRequired(false);
            credentialRepository.findByUserId(userId).ifPresent(credential -> {
                credential.setFailedLoginAttempts(0);
                credential.setLockedUntil(null);
                credential.setLastFailedLoginAt(null);
                credentialRepository.save(credential);
            });
        }
        user = userRepository.save(user);
        authorityService.invalidate(userId);

        int revokedSessions = 0;
        if (status != AccountStatus.ACTIVE) {
            revokedSessions = sessionService.revokeAllForUser(userId, null,
                    "ACCOUNT_" + status.name(), actor.userId(), actor.username());
            List<String> authorizationIds = refreshTokenService.revokeForUser(userId);
            authorizationRevocationService.revokeIds(authorizationIds);
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("previousStatus", previous);
        details.put("newStatus", status);
        details.put("revokedSessions", revokedSessions);
        auditService.success(status == AccountStatus.ACTIVE ? "USER_ACTIVATED" : "USER_STATUS_CHANGED",
                actor.userId(), actor.username(), "USER", userId.toString(), null, details);
        return toResponse(user);
    }

    @Transactional
    public TemporaryPasswordResponse resetPassword(UUID userId, AuditService.Actor actor,
                                                   HttpServletRequest request) {
        String temporaryPassword = passwordService.adminResetPassword(userId, actor.userId(),
                actor.username(), request);
        authorityService.invalidate(userId);
        return new TemporaryPasswordResponse(userId, temporaryPassword, true);
    }

    @Transactional(readOnly = true)
    public UserResponse get(UUID userId) {
        return toResponse(findUser(userId));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(String query, AccountStatus status, Pageable pageable) {
        Page<SsoUser> page = userRepository.search(query == null ? null : query.trim(), status, pageable);
        return PageResponse.from(page, this::toResponse);
    }

    @Transactional(readOnly = true)
    public SsoUser findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found."));
    }

    public UserResponse toResponse(SsoUser user) {
        List<String> roles = userRoleRepository.findRoleCodesByUserId(user.getId());
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getMobileNumber(),
                user.getFirstName(),
                user.getLastName(),
                user.getDisplayName(),
                user.getEmployeeCode(),
                user.getDepartment(),
                user.getDesignation(),
                user.getL1Id(),
                user.getL1Name(),
                user.getL2Id(),
                user.getL2Name(),
                user.getL3Id(),
                user.getL3Name(),
                user.getL4Id(),
                user.getL4Name(),
                user.getL5Id(),
                user.getL5Name(),
                user.getGroundopsRoleId(),
                user.getTenantId(),
                user.getTenantName(),
                user.getStatus(),
                user.isAccountLocked(),
                user.isEmailVerified(),
                user.isMobileVerified(),
                user.isMfaEnabled(),
                user.isPasswordResetRequired(),
                user.getLastLoginAt(),
                user.getCreatedAt(),
                user.getUpdatedAt(),
                roles);
    }

    private void assignDefaultRole(SsoUser user, AuditService.Actor actor) {
        roleRepository.findByRoleCodeIgnoreCase("EMPLOYEE").ifPresent(role -> {
            UserRole userRole = new UserRole();
            userRole.setUserId(user.getId());
            userRole.setRoleId(role.getId());
            userRole.setAssignedBy(actor.userId());
            userRoleRepository.save(userRole);
        });
    }

    private void ensureUniqueUsername(String username, UUID excludeUserId) {
        userRepository.findByUsernameIgnoreCase(username).ifPresent(existing -> {
            if (excludeUserId == null || !existing.getId().equals(excludeUserId)) {
                throw new ConflictException("The username is already in use.");
            }
        });
    }

    private void ensureUniqueEmail(String email, UUID excludeUserId) {
        if (email == null) {
            return;
        }
        userRepository.findByEmailIgnoreCase(email).ifPresent(existing -> {
            if (excludeUserId == null || !existing.getId().equals(excludeUserId)) {
                throw new ConflictException("The email address is already in use.");
            }
        });
    }

    private void ensureUniqueMobile(String mobile, UUID excludeUserId) {
        if (mobile == null) {
            return;
        }
        userRepository.findAll().stream()
                .filter(user -> mobile.equals(user.getMobileNumber()))
                .filter(user -> excludeUserId == null || !user.getId().equals(excludeUserId))
                .findFirst()
                .ifPresent(user -> {
                    throw new ConflictException("The mobile number is already in use.");
                });
    }

    private void ensureUniqueEmployeeCode(String employeeCode, UUID excludeUserId) {
        if (employeeCode == null) {
            return;
        }
        userRepository.findByEmployeeCodeIgnoreCase(employeeCode).ifPresent(existing -> {
            if (excludeUserId == null || !existing.getId().equals(excludeUserId)) {
                throw new ConflictException("The employee code is already in use.");
            }
        });
    }

    public void grantApplicationAccess(UUID userId, UUID applicationId, UUID actorId) {
        SsoApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new NotFoundException("Application not found."));
        UserApplicationAccess access = applicationAccessRepository
                .findByUserIdAndApplicationId(userId, applicationId)
                .orElseGet(() -> {
                    UserApplicationAccess created = new UserApplicationAccess();
                    created.setUserId(userId);
                    created.setApplicationId(applicationId);
                    return created;
                });
        access.setStatus(com.organization.sso.roles.GrantStatus.ACTIVE);
        access.setRevokedAt(null);
        access.setGrantedAt(now());
        access.setGrantedBy(actorId);
        applicationAccessRepository.save(access);
        auditService.success("APPLICATION_ACCESS_GRANTED", actorId, null, "APPLICATION",
                applicationId.toString(), null, Map.of("userId", userId,
                        "applicationCode", application.getApplicationCode()));
    }

    private static String normalizeUsername(String username) {
        String normalized = username == null ? null : username.trim();
        if (normalized == null || normalized.isBlank()) {
            throw new BadRequestException("Username is required.");
        }
        return normalized;
    }

    private static String normalizeEmail(String email) {
        String normalized = trimToNull(email);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }

    private static String resolveDisplayName(String displayName, String firstName,
                                             String lastName, String username) {
        if (displayName != null && !displayName.isBlank()) {
            return displayName.trim();
        }
        String combined = ((firstName == null ? "" : firstName.trim()) + " "
                + (lastName == null ? "" : lastName.trim())).trim();
        return combined.isEmpty() ? username : combined;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean equalsIgnoreCase(String left, String right) {
        return left == null ? right == null : left.equalsIgnoreCase(right);
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
    }
}
