package com.organization.sso.security;

import com.organization.sso.roles.UserRoleRepository;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcUserInfoAuthenticationContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

@Component
public class SsoOidcUserInfoMapper
        implements Function<OidcUserInfoAuthenticationContext, OidcUserInfo> {

    private final SsoUserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

    public SsoOidcUserInfoMapper(SsoUserRepository userRepository,
                                 UserRoleRepository userRoleRepository) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
    }

    @Override
    public OidcUserInfo apply(OidcUserInfoAuthenticationContext context) {
        String principalName = context.getAuthorization().getPrincipalName();
        String subject = principalUserId(principalName);
        String sid = sessionId(principalName);
        Map<String, Object> claims = new LinkedHashMap<>();
        if (subject == null) {
            return new OidcUserInfo(claims);
        }
        claims.put("sub", subject);
        UUID userId = parse(subject);
        SsoUser user = userId == null ? null : userRepository.findById(userId).orElse(null);
        if (user == null) {
            return new OidcUserInfo(claims);
        }
        claims.put("preferred_username", user.getUsername());
        put(claims, "name", user.getDisplayName());
        put(claims, "given_name", user.getFirstName());
        put(claims, "family_name", user.getLastName());
        if (user.getEmail() != null) {
            claims.put("email", user.getEmail());
            claims.put("email_verified", user.isEmailVerified());
        }
        put(claims, "phone_number", user.getMobileNumber());
        claims.put("account_status", user.getStatus().name());
        put(claims, "employee_code", user.getEmployeeCode());
        put(claims, "department", user.getDepartment());
        put(claims, "designation", user.getDesignation());
        put(claims, "role_name", user.getDesignation());
        put(claims, "groundops_role_id", user.getGroundopsRoleId());
        put(claims, "tenant_id", user.getTenantId());
        put(claims, "tenant_name", user.getTenantName());
        put(claims, "l1_id", user.getL1Id());
        put(claims, "l1_name", user.getL1Name());
        put(claims, "l2_id", user.getL2Id());
        put(claims, "l2_name", user.getL2Name());
        put(claims, "l3_id", user.getL3Id());
        put(claims, "l3_name", user.getL3Name());
        put(claims, "l4_id", user.getL4Id());
        put(claims, "l4_name", user.getL4Name());
        put(claims, "l5_id", user.getL5Id());
        put(claims, "l5_name", user.getL5Name());
        List<String> roles = new ArrayList<>(userRoleRepository.findRoleCodesByUserId(userId));
        claims.put("roles", roles);
        if (sid != null) {
            claims.put("sid", sid);
        }
        if (user.getUpdatedAt() != null) {
            claims.put("updated_at", user.getUpdatedAt().toString());
        }
        return new OidcUserInfo(claims);
    }

    private static void put(Map<String, Object> claims, String name, String value) {
        if (value != null && !value.isBlank()) {
            claims.put(name, value);
        }
    }

    private static String sessionId(String principalName) {
        if (principalName == null) {
            return null;
        }
        int index = principalName.indexOf('|');
        return index >= 0 && index < principalName.length() - 1
                ? principalName.substring(index + 1) : null;
    }

    private static String principalUserId(String principalName) {
        if (principalName == null) {
            return null;
        }
        int index = principalName.indexOf('|');
        return index > 0 ? principalName.substring(0, index) : principalName;
    }

    private static UUID parse(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
