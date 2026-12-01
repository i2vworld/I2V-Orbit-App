package com.organization.sso.security;

import com.organization.sso.roles.PermissionRepository;
import com.organization.sso.roles.UserRoleRepository;
import com.organization.sso.users.AccountStatus;
import com.organization.sso.users.SsoUser;
import com.organization.sso.users.SsoUserRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class UserAuthorityService {

    private static final Duration CACHE_TTL = Duration.ofSeconds(60);

    private final SsoUserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final PermissionRepository permissionRepository;
    private final Clock clock;
    private final Map<UUID, CachedAuthorities> cache = new ConcurrentHashMap<>();

    public UserAuthorityService(SsoUserRepository userRepository,
                                UserRoleRepository userRoleRepository,
                                PermissionRepository permissionRepository,
                                Clock clock) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.permissionRepository = permissionRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public LoadedAuthorities load(UUID userId) {
        CachedAuthorities cached = cache.get(userId);
        if (cached != null && cached.expiresAt().isAfter(Instant.now(clock))) {
            return cached.authorities();
        }
        SsoUser user = userRepository.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("Unknown subject"));
        if (user.getStatus() != AccountStatus.ACTIVE || user.isAccountLocked()) {
            throw new BadCredentialsException("Account is not available");
        }
        List<String> roleCodes = userRoleRepository.findRoleCodesByUserId(userId);
        List<String> permissionCodes = permissionRepository.findPermissionCodesByUserId(userId);
        LoadedAuthorities loaded = build(new LinkedHashSet<>(roleCodes), new LinkedHashSet<>(permissionCodes));
        cache.put(userId, new CachedAuthorities(loaded, Instant.now(clock).plus(CACHE_TTL)));
        return loaded;
    }

    public LoadedAuthorities build(Set<String> roleCodes, Set<String> permissionCodes) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        for (String role : roleCodes) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
        }
        for (String permission : permissionCodes) {
            authorities.add(new SimpleGrantedAuthority(permission));
        }
        return new LoadedAuthorities(Set.copyOf(roleCodes), Set.copyOf(permissionCodes), List.copyOf(authorities));
    }

    public void invalidate(UUID userId) {
        cache.remove(userId);
    }

    public record LoadedAuthorities(Set<String> roleCodes,
                                    Set<String> permissionCodes,
                                    List<GrantedAuthority> authorities) {
    }

    private record CachedAuthorities(LoadedAuthorities authorities, Instant expiresAt) {
    }
}
