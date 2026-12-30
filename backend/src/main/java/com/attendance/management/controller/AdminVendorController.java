package com.attendance.management.controller;

import com.attendance.management.dto.AdminVendorDto;
import com.attendance.management.dto.AdminVendorInput;
import com.attendance.management.dto.VendorContextDto;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceRole;
import com.attendance.management.service.AdminVendorService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Vendors endpoints for the Admin workspace and Operations Manager vendor
 * onboarding. The existing /api/admin guard permits Administrators and only
 * the vendor/geo endpoints required by an Operations Manager.
 */
@RestController
@RequestMapping("/api/admin/vendors")
@Validated
public class AdminVendorController {

    private final AdminVendorService adminVendorService;

    public AdminVendorController(AdminVendorService adminVendorService) {
        this.adminVendorService = adminVendorService;
    }

    @GetMapping
    public List<AdminVendorDto> vendors() {
        return adminVendorService.vendors();
    }

    @GetMapping("/context")
    public VendorContextDto context(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof WorkspaceAccess access)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "A valid signed-in user is required.");
        }
        boolean operationsManager = access.role() == WorkspaceRole.OPERATIONS_MANAGER;
        return adminVendorService.vendorContext(access.username(), operationsManager);
    }

    @PostMapping
    public Map<String, Object> createVendor(@RequestBody AdminVendorInput input) {
        adminVendorService.saveVendor(null, input);
        return Map.of("saved", true);
    }

    @PutMapping("/{id}")
    public Map<String, Object> updateVendor(@PathVariable String id,
                                            @RequestBody AdminVendorInput input) {
        adminVendorService.saveVendor(id, input);
        return Map.of("saved", true);
    }

    @GetMapping("/{id}/bills/{billId}/file")
    public ResponseEntity<byte[]> billFile(@PathVariable String id,
                                           @PathVariable String billId) {
        AdminVendorService.VendorBillFile file =
                adminVendorService.findBillFile(id, billId);
        if (file == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Bill file not found.");
        }
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(file.mimeType());
        } catch (RuntimeException ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        ContentDisposition disposition = ContentDisposition.inline()
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(file.bytes());
    }
}
