package com.attendance.management.controller;

import com.attendance.management.dto.AttendanceMetaDto;
import com.attendance.management.dto.AttendanceRecordDto;
import com.attendance.management.dto.AttendanceSummaryDto;
import com.attendance.management.dto.HierarchyNodeDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.service.AttendanceService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/attendance")
@Validated
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @GetMapping("/meta")
    public AttendanceMetaDto meta() {
        return attendanceService.getMeta();
    }

    @GetMapping("/units")
    public List<HierarchyNodeDto> units(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return attendanceService.getUnits(startDate, endDate);
    }

    @GetMapping("/squads")
    public List<HierarchyNodeDto> squads(
            @RequestParam
            @NotBlank(message = "unitId is required")
            @Size(max = 50, message = "unitId must be at most 50 characters") String unitId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return attendanceService.getSquads(unitId, startDate, endDate);
    }

    @GetMapping("/territories")
    public List<HierarchyNodeDto> territories(
            @RequestParam
            @NotBlank(message = "squadId is required")
            @Size(max = 50, message = "squadId must be at most 50 characters") String squadId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return attendanceService.getTerritories(squadId, startDate, endDate);
    }

    @GetMapping("/records")
    public PageResponse<AttendanceRecordDto> records(
            @RequestParam(required = false) @Size(max = 50) String unitId,
            @RequestParam(required = false) @Size(max = 50) String squadId,
            @RequestParam(required = false) @Size(max = 50) String territoryId,
            @RequestParam(required = false) Boolean blankHierarchy,
            @RequestParam(required = false) @Size(max = 100) String search,
            @RequestParam(required = false) @Size(max = 50) String status,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(200) int size) {
        return attendanceService.getRecords(
                unitId, squadId, territoryId, Boolean.TRUE.equals(blankHierarchy),
                search, status, startDate, endDate, page, size);
    }

    @GetMapping("/summary")
    public AttendanceSummaryDto summary(
            @RequestParam(required = false) @Size(max = 50) String unitId,
            @RequestParam(required = false) @Size(max = 50) String squadId,
            @RequestParam(required = false) @Size(max = 50) String territoryId,
            @RequestParam(required = false) @Size(max = 100) String search,
            @RequestParam(required = false) @Size(max = 50) String status,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return attendanceService.getSummary(
                unitId, squadId, territoryId, search, status,
                startDate, endDate);
    }
}
