package com.attendance.management.controller;

import com.attendance.management.dto.LeaveNotificationResponseDto;
import com.attendance.management.dto.LeavePageResponse;
import com.attendance.management.service.LeaveService;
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
@RequestMapping("/api/attendance/leaves")
@Validated
public class LeaveController {

    private final LeaveService leaveService;

    public LeaveController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @GetMapping("/notifications")
    public LeaveNotificationResponseDto notifications() {
        return leaveService.notifications();
    }

    @GetMapping
    public LeavePageResponse leaves(
            @RequestParam(required = false) @Size(max = 120) String unit,
            @RequestParam(required = false) @Size(max = 120) String squad,
            @RequestParam(required = false) @Size(max = 120) String territory,
            @RequestParam(required = false) @Size(max = 120) String fot,
            @RequestParam(required = false) @Size(max = 120) String role,
            @RequestParam(required = false) @Size(max = 120) String purpose,
            @RequestParam(required = false) @Size(max = 80) String userId,
            @RequestParam(required = false) @Size(max = 160) String employeeName,
            @RequestParam(required = false) @Size(max = 160) String approvedBy,
            @RequestParam(required = false) @Min(0) @Max(4) Integer status,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate approvedDate,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "25") @Min(1) @Max(200) int size) {
        return leaveService.getLeaves(
                unit,
                squad,
                territory,
                fot,
                role,
                purpose,
                userId,
                employeeName,
                approvedBy,
                status,
                startDate,
                endDate,
                approvedDate,
                page,
                size);
    }
}
