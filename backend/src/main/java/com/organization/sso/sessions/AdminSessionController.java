package com.organization.sso.sessions;

import com.organization.sso.common.PageResponse;
import com.organization.sso.common.Pagination;
import com.organization.sso.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminSessionController {

    private final SsoSessionService sessionService;
    private final CurrentUser currentUser;

    public AdminSessionController(SsoSessionService sessionService, CurrentUser currentUser) {
        this.sessionService = sessionService;
        this.currentUser = currentUser;
    }

    @GetMapping("/sessions")
    @PreAuthorize("hasAuthority('SSO_SESSION_VIEW')")
    public PageResponse<AdminSessionResponse> sessions(
            @RequestParam(required = false) UUID userId,
            @RequestParam(defaultValue = "true") boolean activeOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        Pageable pageable = Pagination.pageable(page, size, 200, "createdAt");
        Page<SsoSession> result;
        if (userId != null) {
            result = sessionService.listForUser(userId, pageable);
        } else if (activeOnly) {
            result = sessionService.listActive(pageable);
        } else {
            result = sessionService.listAll(pageable);
        }
        return PageResponse.from(result, this::toResponse);
    }

    @GetMapping("/users/{userId}/sessions")
    @PreAuthorize("hasAuthority('SSO_SESSION_VIEW')")
    public PageResponse<AdminSessionResponse> userSessions(
            @PathVariable UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        Pageable pageable = Pagination.pageable(page, size, 200, "createdAt");
        return PageResponse.from(sessionService.listForUser(userId, pageable), this::toResponse);
    }

    @DeleteMapping("/sessions/{sessionId}")
    @PreAuthorize("hasAuthority('SSO_SESSION_REVOKE')")
    public ResponseEntity<Void> revokeSession(@PathVariable UUID sessionId,
                                              HttpServletRequest request) {
        sessionService.revoke(sessionId, "ADMIN_FORCE_LOGOUT", currentUser.userId(),
                currentUser.username());
        return ResponseEntity.noContent().build();
    }

    private AdminSessionResponse toResponse(SsoSession session) {
        return new AdminSessionResponse(session.getId(), session.getUserId(),
                session.getUserAgent(), session.getIpMasked(), session.getCreatedAt(),
                session.getLastAccessedAt(), session.getIdleExpiresAt(), session.getExpiresAt(),
                session.getRevokedAt(), session.getRevokedReason());
    }

    public record AdminSessionResponse(UUID id, UUID userId, String userAgent, String ipMasked,
                                       OffsetDateTime createdAt, OffsetDateTime lastAccessedAt,
                                       OffsetDateTime idleExpiresAt, OffsetDateTime expiresAt,
                                       OffsetDateTime revokedAt, String revokedReason) {
    }
}
