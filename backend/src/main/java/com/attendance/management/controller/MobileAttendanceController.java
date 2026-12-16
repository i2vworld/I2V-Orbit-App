package com.attendance.management.controller;

import com.attendance.management.dto.MobileAttendanceCalendarDto;
import com.attendance.management.dto.MobileAttendanceDto;
import com.attendance.management.dto.MobileAttendanceHistoryDto;
import com.attendance.management.dto.MobileAttendancePunchRequest;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileAttendanceService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mobile attendance endpoints for the authenticated employee.
 *
 * <p>No endpoint accepts an employee id. The identity is always taken from the
 * verified bearer-token principal. All endpoints enforce the configured
 * attendance feature permission through RbacService.</p>
 */
@RestController
@RequestMapping("/api/mobile/attendance")
@Validated
public class MobileAttendanceController {

    private final MobileAttendanceService attendanceService;

    public MobileAttendanceController(MobileAttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @GetMapping("/today")
    public MobileAttendanceDto today() {
        return attendanceService.today(currentUsername());
    }

    @PostMapping("/check-in")
    public MobileAttendanceDto checkIn(
            @RequestBody(required = false) MobileAttendancePunchRequest request) {
        return attendanceService.checkIn(
                currentUsername(),
                request == null ? MobileAttendancePunchRequest.empty() : request);
    }

    @PostMapping("/check-out")
    public MobileAttendanceDto checkOut(
            @RequestBody(required = false) MobileAttendancePunchRequest request) {
        return attendanceService.checkOut(
                currentUsername(),
                request == null ? MobileAttendancePunchRequest.empty() : request);
    }

    @GetMapping("/history")
    public MobileAttendanceHistoryDto history(
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit) {
        return attendanceService.history(currentUsername(), limit);
    }

    @GetMapping("/calendar")
    public MobileAttendanceCalendarDto calendar(
            @RequestParam(required = false) String month) {
        return attendanceService.calendar(currentUsername(), month);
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
