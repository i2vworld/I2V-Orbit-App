package com.organization.sso.security;

import com.organization.sso.users.AccountStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public class SsoUserPrincipal implements UserDetails {

    private final UUID userId;
    private final String username;
    private final String passwordHash;
    private final String displayName;
    private final String email;
    private final boolean emailVerified;
    private final AccountStatus status;
    private final boolean accountLocked;
    private final boolean temporaryLocked;
    private final boolean credentialsExpired;
    private final boolean mustChangePassword;
    private final boolean mfaEnabled;
    private final Set<String> roleCodes;
    private final String ssoSessionId;

    public SsoUserPrincipal(UUID userId,
                            String username,
                            String passwordHash,
                            String displayName,
                            String email,
                            boolean emailVerified,
                            AccountStatus status,
                            boolean accountLocked,
                            boolean temporaryLocked,
                            boolean credentialsExpired,
                            boolean mustChangePassword,
                            boolean mfaEnabled,
                            Set<String> roleCodes,
                            String ssoSessionId) {
        this.userId = userId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.email = email;
        this.emailVerified = emailVerified;
        this.status = status;
        this.accountLocked = accountLocked;
        this.temporaryLocked = temporaryLocked;
        this.credentialsExpired = credentialsExpired;
        this.mustChangePassword = mustChangePassword;
        this.mfaEnabled = mfaEnabled;
        this.roleCodes = roleCodes == null ? Set.of() : Set.copyOf(roleCodes);
        this.ssoSessionId = ssoSessionId;
    }

    public SsoUserPrincipal withSessionId(String sessionId) {
        return new SsoUserPrincipal(userId, username, passwordHash, displayName, email, emailVerified,
                status, accountLocked, temporaryLocked, credentialsExpired, mustChangePassword, mfaEnabled,
                roleCodes, sessionId);
    }

    public UUID getUserId() {
        return userId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getEmail() {
        return email;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public boolean isMfaEnabled() {
        return mfaEnabled;
    }

    public Set<String> getRoleCodes() {
        return roleCodes;
    }

    public String getSsoSessionId() {
        return ssoSessionId;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        for (String role : roleCodes) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
        }
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !accountLocked && !temporaryLocked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return !credentialsExpired;
    }

    @Override
    public boolean isEnabled() {
        return status == AccountStatus.ACTIVE;
    }
}
