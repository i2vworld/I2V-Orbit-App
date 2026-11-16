package com.attendance.management.controller;

import com.attendance.management.dto.CorrectionPageResponse;
import com.attendance.management.service.CorrectionService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/attendance/corrections")
@Validated
public class CorrectionController {

    private final CorrectionService correctionService;

    public CorrectionController(CorrectionService correctionService) {
        this.correctionService = correctionService;
    }

    @GetMapping
    public CorrectionPageResponse corrections(
            @RequestParam(required = false) @Size(max = 120) String squad,
            @RequestParam(required = false) @Size(max = 120) String territory,
            @RequestParam(required = false) @Size(max = 120) String fot,
            @RequestParam(required = false) @Size(max = 160) String requestedBy,
            @RequestParam(required = false) @Size(max = 250) String reason,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate correctionDate,
            @RequestParam(required = false) @Size(max = 160) String approvedBy,
            @RequestParam(required = false) @Size(max = 40) String status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "100") @Min(1) @Max(200) int size) {
        return correctionService.getCorrections(
                squad,
                territory,
                fot,
                requestedBy,
                reason,
                correctionDate,
                approvedBy,
                status,
                page,
                size);
    }
}
