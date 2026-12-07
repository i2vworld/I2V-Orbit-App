package com.attendance.management.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Access to the scope established by {@link BearerTokenInterceptor}.
 *
 * <p>Internal startup/refresh jobs run without an HTTP principal and use the
 * system-wide scope. HTTP API requests are always given an explicit
 * {@link WorkspaceAccess} by the interceptor before reaching a controller.</p>
 */
public final class WorkspaceAccessContext {

    private static final WorkspaceAccess SYSTEM_ADMIN = WorkspaceAccess.admin("system");

    private WorkspaceAccessContext() {
    }

    public static WorkspaceAccess current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof WorkspaceAccess access) {
            return access;
        }
        return SYSTEM_ADMIN;
    }
}
