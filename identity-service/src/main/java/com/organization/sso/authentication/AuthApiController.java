package com.organization.sso.authentication;

import com.organization.sso.audit.AuditService;
import com.organization.sso.authentication.dto.ChangePasswordRequest;
import com.organization.sso.authentication.dto.ForgotPasswordRequest;
import com.organization.sso.authentication.dto.MeResponse;
import com.organization.sso.authentication.dto.ResetPasswordRequest;
import com.organization.sso.common.IpUtils;
import com.organization.sso.exceptions.BadRequestException;
import com.organization.sso.exceptions.NotFoundException;
import com.organization.sso.mfa.MfaService;
import com.organization.sso.password.PasswordService;
import com.organization.sso.security.CurrentUser;
import com.organization.sso.security.RateLimitService;
import com.organization.sso.sessions.SsoSession;
import com.organization.sso.sessions.SsoSessionService;
import com.organization.sso.tokens.AuthorizationRevocationService;
import com.organization.sso.tokens.RefreshTokenService;
import com.organization.sso.users.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthApiController {

    private final CurrentUser currentUser;
    private final UserService userService;
    private final PasswordService passwordService;
    private final SsoSessionService sessionService;
    private final RefreshTokenService refreshTokenService;
    private final AuthorizationRevocationService authorizationRevocationService;
    private final MfaService mfaService;
    private final RateLimitService rateLimitService;
    private final AuditService auditService;

    public AuthApiController(CurrentUser currentUser,
                             UserService userService,
                             PasswordService passwordService,
                             SsoSessionService sessionService,
                             RefreshTokenService refreshTokenService,
                             AuthorizationRevocationService authorizationRevocationService,
                             MfaService mfaService,
                             RateLimitService rateLimitService,
                             AuditService auditService) {
        this.currentUser = currentUser;
        this.userService = userService;
        this.passwordService = passwordService;
        this.sessionService = sessionService;
        this.refreshTokenService = refreshTokenService;
        this.authorizationRevocationService = authorizationRevocationService;
        this.mfaService = mfaService;
        this.rateLimitService = rateLimitService;
        this.auditService = auditService;
    }

    @GetMapping("/me")
    public MeResponse me() {
        UUID userId = currentUser.userId();
        return new MeResponse(userService.get(userId), currentUser.sessionId(),
                mfaService.status(userId));
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                               HttpServletRequest httpRequest) {
        passwordService.changePassword(currentUser.userId(), request.currentPassword(),
                request.newPassword(), currentUser.sessionId(), httpRequest);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest httpRequest) {
        if (!rateLimitService.allow("forgot:" + IpUtils.clientIp(httpRequest))) {
            throw new com.organization.sso.exceptions.TooManyRequestsException(
                    "Too many password reset requests. Try again later.");
        }
        passwordService.requestPasswordReset(request.usernameOrEmail(), httpRequest);
        return ResponseEntity.accepted().body(Map.of(
                "message", "If the account exists, a password reset message will be sent."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request,
                                              HttpServletRequest httpRequest) {
        if (!rateLimitService.allow("reset:" + IpUtils.clientIp(httpRequest))) {
            throw new com.organization.sso.exceptions.TooManyRequestsException(
                    "Too many password reset attempts. Try again later.");
        }
        passwordService.resetPassword(request.token(), request.newPassword(), httpRequest);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        UUID userId = currentUser.userId();
        String sid = currentUser.sessionId();
        if (sid != null) {
            try {
                sessionService.revoke(UUID.fromString(sid), "LOGOUT", userId, currentUser.username());
            } catch (IllegalArgumentException ignored) {
                sessionService.revokeAllForUser(userId, null, "LOGOUT", userId, currentUser.username());
            }
        } else {
            sessionService.revokeAllForUser(userId, null, "LOGOUT", userId, currentUser.username());
        }
        auditService.requestSuccess("LOGOUT", "USER", userId.toString(), Map.of(), request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout-all")
    public ResponseEntity<Map<String, Integer>> logoutAll(HttpServletRequest request) {
        UUID userId = currentUser.userId();
        String username = currentUser.username();
        int sessions = sessionService.revokeAllForUser(userId, null, "LOGOUT_ALL", userId, username);
        List<String> authorizationIds = refreshTokenService.revokeForUser(userId);
        authorizationRevocationService.revokeIds(authorizationIds);
        authorizationRevocationService.revokeByUserId(userId);
        authorizationRevocationService.revokeByPrincipalName(username);
        auditService.requestSuccess("LOGOUT_ALL", "USER", userId.toString(),
                Map.of("revokedSessions", sessions), request);
        return ResponseEntity.ok(Map.of("revokedSessions", sessions));
    }

    @GetMapping("/sessions")
    public List<SessionResponse> sessions() {
        UUID userId = currentUser.userId();
        String currentSid = currentUser.sessionId();
        return sessionService.listActiveForUser(userId).stream()
                .map(session -> toResponse(session, currentSid))
                .toList();
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<Void> revokeSession(@PathVariable UUID sessionId,
                                              HttpServletRequest request) {
        UUID userId = currentUser.userId();
        SsoSession session = sessionService.listActiveForUser(userId).stream()
                .filter(item -> item.getId().equals(sessionId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Session not found."));
        sessionService.revoke(session.getId(), "USER_SESSION_REVOKED", userId, currentUser.username());
        auditService.requestSuccess("SESSION_REVOKED", "SESSION", sessionId.toString(),
                Map.of("selfService", true), request);
        return ResponseEntity.noContent().build();
    }

    private SessionResponse toResponse(SsoSession session, String currentSid) {
        boolean current = currentSid != null && currentSid.equals(session.getId().toString());
        return new SessionResponse(
                session.getId(),
                session.getUserAgent(),
                session.getIpMasked(),
                session.getCreatedAt(),
                session.getLastAccessedAt(),
                session.getIdleExpiresAt(),
                session.getExpiresAt(),
                current);
    }

    public record SessionResponse(
            UUID id,
            String userAgent,
            String ipMasked,
            OffsetDateTime createdAt,
            OffsetDateTime lastAccessedAt,
            OffsetDateTime idleExpiresAt,
            OffsetDateTime expiresAt,
            boolean current) {
    }
}
