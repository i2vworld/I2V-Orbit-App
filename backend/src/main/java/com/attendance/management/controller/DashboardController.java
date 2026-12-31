package com.attendance.management.controller;

import com.attendance.management.dto.AttendanceTrendPointDto;
import com.attendance.management.dto.FieldOpsSummaryDto;
import com.attendance.management.service.DashboardService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Read-only Home dashboard aggregates over the existing GroundOps data.
 * Detailed module records continue to come from their existing endpoints.
 */
@RestController
@RequestMapping("/api/dashboard")
@Validated
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/attendance-trend")
    public List<AttendanceTrendPointDto> attendanceTrend(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return dashboardService.attendanceTrend(startDate, endDate);
    }

    @GetMapping("/field-ops")
    public FieldOpsSummaryDto fieldOps(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return dashboardService.fieldOps(startDate, endDate);
    }
}
