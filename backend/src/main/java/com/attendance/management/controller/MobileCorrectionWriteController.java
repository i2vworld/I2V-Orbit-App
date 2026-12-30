package com.attendance.management.controller;

import com.attendance.management.dto.MobileCorrectionDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileCorrectionWriteService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mobile attendance correction submit (FT0036). The GET list stays in
 * MobileCorrectionsController; this controller adds the POST endpoint.
 */
@RestController
@RequestMapping("/api/mobile/attendance")
@Validated
public class MobileCorrectionWriteController {

    private final MobileCorrectionWriteService correctionWriteService;

    public MobileCorrectionWriteController(MobileCorrectionWriteService correctionWriteService) {
        this.correctionWriteService = correctionWriteService;
    }

    @PostMapping("/corrections")
    public MobileWorkspaceDto.MutationResult submit(
            @RequestBody(required = false) MobileCorrectionDto.CreateRequest request) {
        return correctionWriteService.submit(currentUsername(), request);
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
