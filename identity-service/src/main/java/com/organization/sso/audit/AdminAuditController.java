package com.organization.sso.audit;

import com.organization.sso.common.PageResponse;
import com.organization.sso.common.Pagination;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class AdminAuditController {

    private final AuditLogRepository auditLogRepository;
    private final LoginHistoryRepository loginHistoryRepository;

    public AdminAuditController(AuditLogRepository auditLogRepository,
                                LoginHistoryRepository loginHistoryRepository) {
        this.auditLogRepository = auditLogRepository;
        this.loginHistoryRepository = loginHistoryRepository;
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasAuthority('SSO_AUDIT_VIEW')")
    public PageResponse<AuditLogResponse> list(
            @RequestParam(required = false) UUID actorUserId,
            @RequestParam(required = false) UUID applicationId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String entityId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            OffsetDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            OffsetDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        Pageable pageable = Pagination.pageable(page, size, 200, "createdAt");
        Page<AuditLog> results = auditLogRepository.findAll(
                specification(actorUserId, applicationId, action, entityType, entityId, from, to),
                pageable);
        return PageResponse.from(results, this::toResponse);
    }

    @GetMapping("/audit-logs/users/{userId}")
    @PreAuthorize("hasAuthority('SSO_AUDIT_VIEW')")
    public PageResponse<AuditLogResponse> listForUser(
            @PathVariable UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        Pageable pageable = Pagination.pageable(page, size, 200, "createdAt");
        return PageResponse.from(auditLogRepository.findByActorUserId(userId, pageable),
                this::toResponse);
    }

    @GetMapping("/audit-logs/applications/{applicationId}")
    @PreAuthorize("hasAuthority('SSO_AUDIT_VIEW')")
    public PageResponse<AuditLogResponse> listForApplication(
            @PathVariable UUID applicationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        Pageable pageable = Pagination.pageable(page, size, 200, "createdAt");
        return PageResponse.from(auditLogRepository.findByApplicationId(applicationId, pageable),
                this::toResponse);
    }

    @GetMapping("/admin/login-history")
    @PreAuthorize("hasAuthority('SSO_AUDIT_VIEW')")
    public PageResponse<LoginHistoryResponse> loginHistory(
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) LoginEventType eventType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            OffsetDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            OffsetDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        Pageable pageable = Pagination.pageable(page, size, 200, "createdAt");
        Specification<LoginHistory> spec = Specification.where(null);
        if (userId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("userId"), userId));
        }
        if (eventType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("eventType"), eventType));
        }
        if (from != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), from));
        }
        if (to != null) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("createdAt"), to));
        }
        return PageResponse.from(loginHistoryRepository.findAll(spec, pageable), this::toResponse);
    }

    private Specification<AuditLog> specification(UUID actorUserId, UUID applicationId,
                                                  String action, String entityType, String entityId,
                                                  OffsetDateTime from, OffsetDateTime to) {
        Specification<AuditLog> spec = Specification.where(null);
        if (actorUserId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("actorUserId"), actorUserId));
        }
        if (applicationId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("applicationId"), applicationId));
        }
        if (action != null && !action.isBlank()) {
            String pattern = "%" + action.trim().toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.get("action")), pattern));
        }
        if (entityType != null && !entityType.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("entityType"), entityType));
        }
        if (entityId != null && !entityId.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("entityId"), entityId));
        }
        if (from != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), from));
        }
        if (to != null) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("createdAt"), to));
        }
        return spec;
    }

    private AuditLogResponse toResponse(AuditLog log) {
        return new AuditLogResponse(log.getId(), log.getActorUserId(), log.getActorUsername(),
                log.getAction(), log.getEntityType(), log.getEntityId(), log.getApplicationId(),
                log.getOutcome(), log.getDetails(), log.getCreatedAt());
    }

    private LoginHistoryResponse toResponse(LoginHistory history) {
        return new LoginHistoryResponse(history.getId(), history.getUserId(),
                history.getUsernameAttempted(), history.getEventType(), history.getIpMasked(),
                history.getUserAgent(), history.getFailureReason(), history.getCreatedAt());
    }

    public record AuditLogResponse(Long id, UUID actorUserId, String actorUsername, String action,
                                   String entityType, String entityId, UUID applicationId,
                                   AuditOutcome outcome, String details, OffsetDateTime createdAt) {
    }

    public record LoginHistoryResponse(Long id, UUID userId, String usernameAttempted,
                                       LoginEventType eventType, String ipMasked, String userAgent,
                                       String failureReason, OffsetDateTime createdAt) {
    }
}
