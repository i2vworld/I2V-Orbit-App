package com.organization.sso.migration;

import com.organization.sso.applications.SsoApplication;
import com.organization.sso.applications.SsoApplicationRepository;
import com.organization.sso.roles.GrantStatus;
import com.organization.sso.roles.Role;
import com.organization.sso.roles.RoleRepository;
import com.organization.sso.roles.RoleType;
import com.organization.sso.roles.UserApplicationAccess;
import com.organization.sso.roles.UserApplicationAccessRepository;
import com.organization.sso.roles.UserRole;
import com.organization.sso.roles.UserRoleRepository;
import com.organization.sso.users.AccountStatus;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import com.organization.sso.users.UserCredential;
import com.organization.sso.users.UserCredentialRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class GroundOpsUserImporter {

    private final SsoUserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserApplicationAccessRepository accessRepository;
    private final SsoApplicationRepository applicationRepository;
    private final ExternalIdentityMappingRepository mappingRepository;
    private final Clock clock;

    public GroundOpsUserImporter(SsoUserRepository userRepository,
                                 UserCredentialRepository credentialRepository,
                                 RoleRepository roleRepository,
                                 UserRoleRepository userRoleRepository,
                                 UserApplicationAccessRepository accessRepository,
                                 SsoApplicationRepository applicationRepository,
                                 ExternalIdentityMappingRepository mappingRepository,
                                 Clock clock) {
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.accessRepository = accessRepository;
        this.applicationRepository = applicationRepository;
        this.mappingRepository = mappingRepository;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ImportResult importOne(GroundOpsEmployee employee, String rolePrefix, String defaultRoleCode) {
        if (employee.externalId() == null || employee.externalId().isBlank()) {
            return ImportResult.failed("Missing GroundOps external identifier.");
        }
        if (employee.username() == null || employee.username().isBlank()) {
            return ImportResult.failed("Missing username.");
        }
        Optional<ExternalIdentityMapping> existingMapping = mappingRepository
                .findByProviderAndExternalUserId("GROUNDOPS", employee.externalId());
        if (existingMapping.isPresent()) {
            return ImportResult.duplicate(false);
        }

        SsoApplication application = applicationRepository
                .findByApplicationCodeIgnoreCase("GROUNDOPS")
                .orElseThrow(() -> new IllegalStateException("GROUNDOPS application is not registered."));

        SsoUser user = userRepository.findByUsernameIgnoreCase(employee.username().trim()).orElse(null);
        boolean linked = user != null;
        boolean resetRequired = false;
        if (user == null) {
            user = new SsoUser();
            user.setUsername(employee.username().trim());
            user.setFirstName(trimToNull(employee.firstName()));
            user.setLastName(trimToNull(employee.lastName()));
            user.setDisplayName(resolveDisplayName(employee));
            user.setMobileNumber(trimToNull(employee.mobile()));
            user.setEmployeeCode(trimToNull(employee.employeeCode()));
            user.setDepartment(trimToNull(employee.unitName()));
            user.setDesignation(trimToNull(employee.roleName()));
            user.setStatus(employee.isActive() ? AccountStatus.ACTIVE : AccountStatus.INACTIVE);
            user.setAccountLocked(false);
            user.setEmailVerified(false);
            user.setMobileVerified(false);
            user.setMfaEnabled(false);
            user.setPasswordResetRequired(true);
            user = userRepository.save(user);

            UserCredential credential = new UserCredential();
            credential.setUserId(user.getId());
            credential.setPasswordHash(null);
            credential.setPasswordAlgorithm(null);
            credential.setMustChangePassword(true);
            credentialRepository.save(credential);
            resetRequired = true;
        } else {
            resetRequired = !credentialRepository.findByUserId(user.getId())
                    .map(UserCredential::hasPassword).orElse(false);
        }

        ExternalIdentityMapping mapping = new ExternalIdentityMapping();
        mapping.setUserId(user.getId());
        mapping.setProvider("GROUNDOPS");
        mapping.setExternalUserId(employee.externalId());
        mapping.setExternalUsername(employee.username());
        mapping.setExternalEmployeeCode(trimToNull(employee.employeeCode()));
        mapping.setSourceSystem("GroundOps AttendanceManagementDB.dbo.UserDetails");
        mapping.setPasswordResetRequired(resetRequired);
        mapping.setCreatedAt(now());
        mapping.setUpdatedAt(now());
        mappingRepository.save(mapping);

        String roleCode = mapRoleCode(employee.roleName(), rolePrefix, defaultRoleCode);
        Role role = ensureApplicationRole(roleCode, employee.roleName(), application.getId());
        if (!userRoleRepository.existsByUserIdAndRoleId(user.getId(), role.getId())) {
            UserRole userRole = new UserRole();
            userRole.setUserId(user.getId());
            userRole.setRoleId(role.getId());
            userRole.setApplicationId(application.getId());
            userRole.setAssignedAt(now());
            userRoleRepository.save(userRole);
        }

        SsoUser finalUser = user;
        UserApplicationAccess access = accessRepository
                .findByUserIdAndApplicationId(finalUser.getId(), application.getId())
                .orElseGet(() -> {
                    UserApplicationAccess created = new UserApplicationAccess();
                    created.setUserId(finalUser.getId());
                    created.setApplicationId(application.getId());
                    return created;
                });
        access.setStatus(GrantStatus.ACTIVE);
        access.setGrantedAt(now());
        access.setRevokedAt(null);
        accessRepository.save(access);

        return ImportResult.migrated(linked, resetRequired, !employee.isActive());
    }

    private Role ensureApplicationRole(String roleCode, String roleName, UUID applicationId) {
        return roleRepository.findByRoleCodeIgnoreCase(roleCode).orElseGet(() -> {
            Role role = new Role();
            role.setRoleCode(roleCode);
            role.setRoleName(roleName == null || roleName.isBlank() ? roleCode : roleName.trim());
            role.setDescription("Imported from GroundOps.");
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
        String prefix = rolePrefix == null ? "GROUNDOPS_" : rolePrefix;
        String code = normalized.startsWith(prefix) ? normalized : prefix + normalized;
        return code.length() > 100 ? code.substring(0, 100) : code;
    }

    private static String resolveDisplayName(GroundOpsEmployee employee) {
        String combined = ((employee.firstName() == null ? "" : employee.firstName().trim()) + " "
                + (employee.lastName() == null ? "" : employee.lastName().trim())).trim();
        return combined.isEmpty() ? employee.username().trim() : combined;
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

    public record ImportResult(String outcome, String message, boolean linked,
                               boolean passwordResetRequired, boolean inactive) {

        static ImportResult migrated(boolean linked, boolean resetRequired, boolean inactive) {
            return new ImportResult(linked ? "LINKED" : "MIGRATED", null, linked, resetRequired, inactive);
        }

        static ImportResult duplicate(boolean inactive) {
            return new ImportResult("DUPLICATE", null, false, false, inactive);
        }

        static ImportResult failed(String message) {
            return new ImportResult("FAILED", message, false, false, false);
        }
    }
}
