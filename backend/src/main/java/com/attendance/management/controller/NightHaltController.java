package com.attendance.management.controller;

import com.attendance.management.dto.NightHaltPageResponse;
import com.attendance.management.service.NightHaltService;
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
@RequestMapping("/api/attendance/night-halt")
@Validated
public class NightHaltController {

    private final NightHaltService nightHaltService;

    public NightHaltController(NightHaltService nightHaltService) {
        this.nightHaltService = nightHaltService;
    }

    @GetMapping
    public NightHaltPageResponse nightHalts(
            @RequestParam(required = false) @Size(max = 120) String squad,
            @RequestParam(required = false) @Size(max = 120) String territory,
            @RequestParam(required = false) @Size(max = 120) String fot,
            @RequestParam(required = false) @Size(max = 80) String userId,
            @RequestParam(required = false) @Size(max = 160) String name,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "25") @Min(1) @Max(200) int size) {
        return nightHaltService.getNightHalts(
                squad,
                territory,
                fot,
                userId,
                name,
                startDate,
                endDate,
                page,
                size);
    }
}
