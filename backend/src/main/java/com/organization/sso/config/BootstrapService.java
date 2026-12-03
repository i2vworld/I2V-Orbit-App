package com.organization.sso.config;

import com.organization.sso.applications.ApplicationService;
import com.organization.sso.audit.AuditService;
import com.organization.sso.password.PasswordPolicyService;
import com.organization.sso.roles.Role;
import com.organization.sso.roles.RoleRepository;
import com.organization.sso.roles.UserRole;
import com.organization.sso.roles.UserRoleRepository;
import com.organization.sso.users.AccountStatus;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import com.organization.sso.users.UserCredential;
import com.organization.sso.users.UserCredentialRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class BootstrapService {

    private static final Logger log = LoggerFactory.getLogger(BootstrapService.class);

    private final SsoProperties properties;
    private final SsoUserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicyService passwordPolicyService;
    private final ApplicationService applicationService;
    private final AuditService auditService;

    public BootstrapService(SsoProperties properties,
                            SsoUserRepository userRepository,
                            UserCredentialRepository credentialRepository,
                            RoleRepository roleRepository,
                            UserRoleRepository userRoleRepository,
                            PasswordEncoder passwordEncoder,
                            PasswordPolicyService passwordPolicyService,
                            ApplicationService applicationService,
                            AuditService auditService) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyService = passwordPolicyService;
        this.applicationService = applicationService;
        this.auditService = auditService;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(100)
    @Transactional
    public void bootstrap() {
        bootstrapAdmin();
        bootstrapGroundOpsClient();
    }

    private void bootstrapAdmin() {
        SsoProperties.Admin admin = properties.getBootstrap().getAdmin();
        if (!admin.isEnabled() || userRepository.count() > 0) {
            return;
        }
        if (admin.getUsername() == null || admin.getUsername().isBlank()
                || admin.getPassword() == null || admin.getPassword().isBlank()) {
            log.warn("No users exist and no bootstrap administrator credentials were supplied. "
                    + "Set SSO_BOOTSTRAP_ADMIN_USERNAME and SSO_BOOTSTRAP_ADMIN_PASSWORD.");
            return;
        }
        SsoUser user = new SsoUser();
        user.setUsername(admin.getUsername().trim());
        user.setEmail(admin.getEmail() == null || admin.getEmail().isBlank()
                ? null : admin.getEmail().trim().toLowerCase());
        user.setDisplayName(admin.getUsername().trim());
        user.setStatus(AccountStatus.ACTIVE);
        user.setPasswordResetRequired(false);
        user.setEmailVerified(false);
        passwordPolicyService.validate(user, admin.getPassword());
        user = userRepository.save(user);

        UserCredential credential = new UserCredential();
        credential.setUserId(user.getId());
        credential.setPasswordHash(passwordEncoder.encode(admin.getPassword()));
        credential.setPasswordAlgorithm("argon2id");
        credential.setPasswordChangedAt(java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC));
        credential.setMustChangePassword(false);
        credentialRepository.save(credential);

        Role role = roleRepository.findByRoleCodeIgnoreCase("SUPER_ADMIN")
                .orElseThrow(() -> new IllegalStateException(
                        "The SUPER_ADMIN role is missing. Check Flyway migrations."));
        UserRole userRole = new UserRole();
        userRole.setUserId(user.getId());
        userRole.setRoleId(role.getId());
        userRoleRepository.save(userRole);
        auditService.success("BOOTSTRAP_ADMIN_CREATED", user.getId(), user.getUsername(), "USER",
                user.getId().toString(), null, Map.of("role", "SUPER_ADMIN"));
        log.info("Bootstrap administrator {} created.", user.getUsername());
    }

    private void bootstrapGroundOpsClient() {
        SsoProperties.GroundOpsClient client = properties.getBootstrap().getGroundopsClient();
        if (!client.isEnabled()) {
            return;
        }
        if (client.getClientSecret() == null || client.getClientSecret().isBlank()) {
            throw new IllegalStateException(
                    "SSO_GROUNDOPS_CLIENT_SECRET is required when the GroundOps client bootstrap is enabled.");
        }
        applicationService.ensureBootstrapClient("GROUNDOPS", client.getClientId(),
                client.getClientSecret(), client.getRedirectUris(),
                client.getPostLogoutRedirectUris());
        log.info("GroundOps OIDC client {} is registered.", client.getClientId());
    }
}
