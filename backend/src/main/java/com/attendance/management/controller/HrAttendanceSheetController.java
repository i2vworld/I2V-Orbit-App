package com.attendance.management.controller;

import com.attendance.management.dto.HrAttendanceSheetDto;
import com.attendance.management.service.HrAttendanceSheetService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Styled monthly attendance workbook data for the HR view download. */
@RestController
@RequestMapping("/api/attendance")
public class HrAttendanceSheetController {

    private final HrAttendanceSheetService service;

    public HrAttendanceSheetController(HrAttendanceSheetService service) {
        this.service = service;
    }

    @GetMapping("/hr-sheet")
    public HrAttendanceSheetDto sheet(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return service.getSheet(startDate, endDate);
    }
}
