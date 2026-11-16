package com.attendance.management.controller;

import com.attendance.management.dto.EmployeeStatsPageDto;
import com.attendance.management.service.EmployeeStatsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Read-only per-employee aggregates for the HR and Admin attendance views.
 */
@RestController
@RequestMapping("/api/attendance")
public class EmployeeStatsController {

    private final EmployeeStatsService employeeStatsService;

    public EmployeeStatsController(EmployeeStatsService employeeStatsService) {
        this.employeeStatsService = employeeStatsService;
    }

    @GetMapping("/employee-stats")
    public EmployeeStatsPageDto employeeStats(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return employeeStatsService.getEmployeeStats(startDate, endDate);
    }
}
