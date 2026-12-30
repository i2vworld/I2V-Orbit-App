package com.attendance.management.controller;

import com.attendance.management.dto.MobileExpenseDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileExpenseService;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Mobile expense detail, settings, multi-item submit, approve/reject and local
 * bill proof serving. The bearer-token principal is the only accepted
 * identity; feature, ownership, supervisor and window checks live in
 * MobileExpenseService.
 */
@RestController
@RequestMapping("/api/mobile/workspace/expenses")
@Validated
public class MobileExpenseController {

    private final MobileExpenseService service;

    public MobileExpenseController(MobileExpenseService service) {
        this.service = service;
    }

    @GetMapping("/settings")
    public MobileExpenseDto.Settings settings() {
        return service.settings(currentUsername());
    }

    @GetMapping("/{id}")
    public MobileExpenseDto.Detail detail(@PathVariable @Size(max = 64) String id) {
        return service.detail(currentUsername(), id);
    }

    @PostMapping("/submit")
    public MobileWorkspaceDto.MutationResult submit(
            @RequestParam(required = false) @Size(max = 64) String expenseId,
            @RequestParam(required = false) @Size(max = 20000) String items,
            @RequestParam(required = false) @Size(max = 20) String expenseDate,
            @RequestParam(required = false) @Size(max = 2000) String remarks,
            @RequestParam(required = false) @Size(max = 64) String activityId,
            @RequestParam(required = false) @Size(max = 4000) String keepProofs,
            @RequestPart(value = "billPhotos", required = false) MultipartFile[] billPhotos) {
        return service.submit(
                currentUsername(), expenseId, items, expenseDate, remarks,
                activityId, keepProofs, billPhotos);
    }

    @PostMapping("/{id}/approve")
    public MobileWorkspaceDto.MutationResult approve(
            @PathVariable @Size(max = 64) String id,
            @RequestBody(required = false) MobileExpenseDto.ReviewRequest request) {
        return service.approve(currentUsername(), id, request == null ? null : request.remarks());
    }

    @PostMapping("/{id}/reject")
    public MobileWorkspaceDto.MutationResult reject(
            @PathVariable @Size(max = 64) String id,
            @RequestBody(required = false) MobileExpenseDto.ReviewRequest request) {
        return service.reject(currentUsername(), id, request == null ? null : request.remarks());
    }

    @GetMapping("/proofs/{fileName}")
    public ResponseEntity<Resource> proof(@PathVariable String fileName) {
        Resource resource = service.proof(currentUsername(), fileName);
        MediaType mediaType = MediaTypeFactory.getMediaType(fileName)
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok().contentType(mediaType).body(resource);
    }

    private static String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication == null ? null : authentication.getPrincipal();
        if (!(principal instanceof WorkspaceAccess access) || access.username() == null) {
            throw new InvalidCredentialsException();
        }
        return access.username();
    }
}
