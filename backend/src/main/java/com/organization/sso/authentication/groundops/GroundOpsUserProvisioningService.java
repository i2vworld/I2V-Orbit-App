package com.organization.sso.authentication.groundops;

import com.organization.sso.applications.SsoApplication;
import com.organization.sso.applications.SsoApplicationRepository;
import com.organization.sso.config.SsoProperties;
import com.organization.sso.exceptions.ConflictException;
import com.organization.sso.migration.ExternalIdentityMapping;
import com.organization.sso.migration.ExternalIdentityMappingRepository;
import com.organization.sso.roles.GrantStatus;
import com.organization.sso.roles.Role;
import com.organization.sso.roles.RoleRepository;
import com.organization.sso.roles.RoleType;
import com.organization.sso.roles.UserApplicationAccess;
import com.organization.sso.roles.UserApplicationAccessRepository;
import com.organization.sso.roles.UserRole;
import com.organization.sso.roles.UserRoleRepository;
import com.organization.sso.security.UserAuthorityService;
import com.organization.sso.users.AccountStatus;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import com.organization.sso.users.UserCredential;
import com.organization.sso.users.UserCredentialRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class GroundOpsUserProvisioningService {

    private static final String PROVIDER = "GROUNDOPS";

    private final SsoUserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final ExternalIdentityMappingRepository mappingRepository;
    private final SsoApplicationRepository applicationRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserApplicationAccessRepository accessRepository;
    private final UserAuthorityService authorityService;
    private final SsoProperties properties;
    private final Clock clock;

    public GroundOpsUserProvisioningService(SsoUserRepository userRepository,
                                            UserCredentialRepository credentialRepository,
                                            ExternalIdentityMappingRepository mappingRepository,
                                            SsoApplicationRepository applicationRepository,
                                            RoleRepository roleRepository,
                                            UserRoleRepository userRoleRepository,
                                            UserApplicationAccessRepository accessRepository,
                                            UserAuthorityService authorityService,
                                            SsoProperties properties,
                                            Clock clock) {
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.mappingRepository = mappingRepository;
        this.applicationRepository = applicationRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.accessRepository = accessRepository;
        this.authorityService = authorityService;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public SsoUser provision(GroundOpsIdentity identity) {
        if (identity.externalId() == null || identity.externalId().isBlank()) {
            throw new ConflictException("The GroundOps employee identifier is missing.");
        }
        if (identity.username() == null || identity.username().isBlank()) {
            throw new ConflictException("The GroundOps employee username is missing.");
        }
        SsoApplication application = applicationRepository
                .findByApplicationCodeIgnoreCase("GROUNDOPS")
                .orElseThrow(() -> new IllegalStateException(
                        "The GROUNDOPS application is not registered in the SSO database."));

        Optional<ExternalIdentityMapping> mapping = mappingRepository
                .findByProviderAndExternalUserId(PROVIDER, identity.externalId());
        SsoUser user = mapping.flatMap(item -> userRepository.findById(item.getUserId()))
                .orElseGet(() -> userRepository.findByUsernameIgnoreCase(identity.username().trim())
                        .orElse(null));

        if (user == null) {
            user = createUser(identity);
        } else {
            updateUser(user, identity);
        }
        upsertMapping(user, identity);
        syncRoles(user, identity, application);
        authorityService.invalidate(user.getId());
        return user;
    }

    private SsoUser createUser(GroundOpsIdentity identity) {
        OffsetDateTime now = now();
        SsoUser user = new SsoUser();
        user.setUsername(identity.username().trim());
        user.setFirstName(trimToNull(identity.firstName()));
        user.setLastName(trimToNull(identity.lastName()));
        user.setDisplayName(displayName(identity));
        user.setEmail(safeEmail(trimToNull(identity.email()), null, null));
        user.setMobileNumber(trimToNull(identity.mobile()));
        user.setEmployeeCode(trimToNull(identity.employeeCode()));
        user.setDepartment(trimToNull(identity.l2Name()));
        user.setDesignation(trimToNull(identity.roleName()));
        user.setL1Id(trimToNull(identity.l1Id()));
        user.setL1Name(trimToNull(identity.l1Name()));
        user.setL2Id(trimToNull(identity.l2Id()));
        user.setL2Name(trimToNull(identity.l2Name()));
        user.setL3Id(trimToNull(identity.l3Id()));
        user.setL3Name(trimToNull(identity.l3Name()));
        user.setL4Id(trimToNull(identity.l4Id()));
        user.setL4Name(trimToNull(identity.l4Name()));
        user.setL5Id(trimToNull(identity.l5Id()));
        user.setL5Name(trimToNull(identity.l5Name()));
        user.setGroundopsRoleId(trimToNull(identity.roleId()));
        user.setTenantId(trimToNull(identity.tenantId()));
        user.setTenantName(trimToNull(identity.tenantName()));
        user.setStatus(identity.active() ? AccountStatus.ACTIVE : AccountStatus.INACTIVE);
        user.setAccountLocked(false);
        user.setEmailVerified(false);
        user.setMobileVerified(false);
        user.setMfaEnabled(false);
        user.setPasswordResetRequired(false);
        user = userRepository.save(user);

        UserCredential credential = new UserCredential();
        credential.setUserId(user.getId());
        credential.setPasswordHash(null);
        credential.setPasswordAlgorithm("EXTERNAL_GROUNDOPS");
        credential.setPasswordChangedAt(now);
        credential.setMustChangePassword(false);
        credentialRepository.save(credential);
        return user;
    }

    private void updateUser(SsoUser user, GroundOpsIdentity identity) {
        user.setFirstName(firstNonNull(identity.firstName(), user.getFirstName()));
        user.setLastName(firstNonNull(identity.lastName(), user.getLastName()));
        user.setDisplayName(displayName(identity));
        String currentEmail = user.getEmail();
        user.setEmail(safeEmail(firstNonNull(identity.email(), currentEmail), user.getId(), currentEmail));
        user.setMobileNumber(firstNonNull(identity.mobile(), user.getMobileNumber()));
        user.setEmployeeCode(firstNonNull(identity.employeeCode(), user.getEmployeeCode()));
        user.setDepartment(firstNonNull(identity.l2Name(), user.getDepartment()));
        user.setDesignation(firstNonNull(identity.roleName(), user.getDesignation()));
        user.setL1Id(firstNonNull(identity.l1Id(), user.getL1Id()));
        user.setL1Name(firstNonNull(identity.l1Name(), user.getL1Name()));
        user.setL2Id(firstNonNull(identity.l2Id(), user.getL2Id()));
        user.setL2Name(firstNonNull(identity.l2Name(), user.getL2Name()));
        user.setL3Id(firstNonNull(identity.l3Id(), user.getL3Id()));
        user.setL3Name(firstNonNull(identity.l3Name(), user.getL3Name()));
        user.setL4Id(firstNonNull(identity.l4Id(), user.getL4Id()));
        user.setL4Name(firstNonNull(identity.l4Name(), user.getL4Name()));
        user.setL5Id(firstNonNull(identity.l5Id(), user.getL5Id()));
        user.setL5Name(firstNonNull(identity.l5Name(), user.getL5Name()));
        user.setGroundopsRoleId(firstNonNull(identity.roleId(), user.getGroundopsRoleId()));
        user.setTenantId(firstNonNull(identity.tenantId(), user.getTenantId()));
        user.setTenantName(firstNonNull(identity.tenantName(), user.getTenantName()));
        if (user.getStatus() != AccountStatus.LOCKED && user.getStatus() != AccountStatus.SUSPENDED) {
            user.setStatus(identity.active() ? AccountStatus.ACTIVE : AccountStatus.INACTIVE);
        }
        user.setPasswordResetRequired(false);
        userRepository.save(user);

        credentialRepository.findByUserId(user.getId()).orElseGet(() -> {
            UserCredential credential = new UserCredential();
            credential.setUserId(user.getId());
            credential.setPasswordHash(null);
            credential.setPasswordAlgorithm("EXTERNAL_GROUNDOPS");
            credential.setPasswordChangedAt(now());
            credential.setMustChangePassword(false);
            return credentialRepository.save(credential);
        });
    }

    private void upsertMapping(SsoUser user, GroundOpsIdentity identity) {
        ExternalIdentityMapping mapping = mappingRepository
                .findByProviderAndExternalUserId(PROVIDER, identity.externalId())
                .orElseGet(() -> mappingRepository
                        .findByUserIdAndProvider(user.getId(), PROVIDER)
                        .orElseGet(ExternalIdentityMapping::new));
        mapping.setUserId(user.getId());
        mapping.setProvider(PROVIDER);
        mapping.setExternalUserId(identity.externalId());
        mapping.setExternalUsername(identity.username());
        mapping.setExternalEmployeeCode(trimToNull(identity.employeeCode()));
        mapping.setSourceSystem("GroundOps Azure SQL dbo.UserDetails");
        mapping.setPasswordResetRequired(false);
        if (mapping.getCreatedAt() == null) {
            mapping.setCreatedAt(now());
        }
        mapping.setUpdatedAt(now());
        mappingRepository.save(mapping);
    }

    private void syncRoles(SsoUser user, GroundOpsIdentity identity, SsoApplication application) {
        String mappedCode = mapRoleCode(identity.roleName(),
                properties.getGroundops().getRolePrefix(),
                properties.getGroundops().getDefaultRole());
        Set<String> desiredCodes = new HashSet<>();
        desiredCodes.add(mappedCode);

        List<UserRole> current = userRoleRepository.findByUserId(user.getId());
        for (UserRole assignment : current) {
            Role role = roleRepository.findById(assignment.getRoleId()).orElse(null);
            if (role == null) {
                continue;
            }
            boolean groundOpsRole = application.getId().equals(role.getApplicationId())
                    || role.getRoleCode().startsWith(properties.getGroundops().getRolePrefix());
            if (groundOpsRole && !desiredCodes.contains(role.getRoleCode())) {
                userRoleRepository.deleteByUserIdAndRoleId(user.getId(), role.getId());
            }
        }

        for (String code : desiredCodes) {
            Role role = ensureRole(code, identity.roleName(), application.getId());
            if (!userRoleRepository.existsByUserIdAndRoleId(user.getId(), role.getId())) {
                UserRole assignment = new UserRole();
                assignment.setUserId(user.getId());
                assignment.setRoleId(role.getId());
                assignment.setApplicationId(application.getId());
                assignment.setAssignedAt(now());
                userRoleRepository.save(assignment);
            }
        }

        UserApplicationAccess access = accessRepository
                .findByUserIdAndApplicationId(user.getId(), application.getId())
                .orElseGet(() -> {
                    UserApplicationAccess created = new UserApplicationAccess();
                    created.setUserId(user.getId());
                    created.setApplicationId(application.getId());
                    return created;
                });
        access.setStatus(GrantStatus.ACTIVE);
        access.setGrantedAt(now());
        access.setRevokedAt(null);
        accessRepository.save(access);
    }

    private Role ensureRole(String code, String roleName, UUID applicationId) {
        return roleRepository.findByRoleCodeIgnoreCase(code).orElseGet(() -> {
            Role role = new Role();
            role.setRoleCode(code);
            role.setRoleName(roleName == null || roleName.isBlank() ? code : roleName.trim());
            role.setDescription("GroundOps role imported from the existing employee directory.");
            role.setRoleType(RoleType.APPLICATION);
            role.setApplicationId(applicationId);
            role.setSystemRole(false);
            return roleRepository.save(role);
        });
    }

    static String mapRoleCode(String roleName, String rolePrefix, String defaultRoleCode) {
        if (roleName == null || roleName.isBlank()) {
            return defaultRoleCode;
        }
        String normalized = roleName.trim().toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (normalized.isEmpty()) {
            return defaultRoleCode;
        }
        String prefix = rolePrefix == null || rolePrefix.isBlank() ? "GROUNDOPS_" : rolePrefix;
        String code = normalized.startsWith(prefix) ? normalized : prefix + normalized;
        return code.length() > 100 ? code.substring(0, 100) : code;
    }

    private static String displayName(GroundOpsIdentity identity) {
        String combined = ((identity.firstName() == null ? "" : identity.firstName().trim()) + " "
                + (identity.lastName() == null ? "" : identity.lastName().trim())).trim();
        return combined.isEmpty() ? identity.username().trim() : combined;
    }

    private String safeEmail(String candidate, UUID existingUserId, String fallback) {
        if (candidate == null) {
            return fallback;
        }
        String normalized = candidate.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmailIgnoreCase(normalized)
                .filter(existing -> existingUserId == null || !existing.getId().equals(existingUserId))
                .map(existing -> fallback)
                .orElse(normalized);
    }

    private static String firstNonNull(String candidate, String fallback) {
        return candidate == null || candidate.isBlank() ? fallback : candidate.trim();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
    }
}
