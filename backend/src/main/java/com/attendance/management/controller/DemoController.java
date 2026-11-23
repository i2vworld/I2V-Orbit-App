package com.attendance.management.controller;

import com.attendance.management.dto.DemoSummaryDto;
import com.attendance.management.service.DemoService;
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
@RequestMapping("/api/demos")
@Validated
public class DemoController {

    private final DemoService demoService;

    public DemoController(DemoService demoService) {
        this.demoService = demoService;
    }

    @GetMapping("/summary")
    public DemoSummaryDto summary(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) @Size(max = 20) String source,
            @RequestParam(required = false) @Size(max = 120) String unit,
            @RequestParam(required = false) @Size(max = 120) String squad,
            @RequestParam(required = false) @Size(max = 120) String territory,
            @RequestParam(required = false) @Size(max = 120) String fot,
            @RequestParam(required = false) @Size(max = 50) List<String> brands,
            @RequestParam(required = false) @Size(max = 50) List<String> crops) {
        return demoService.summary(
                startDate, endDate, source, unit, squad, territory, fot, brands, crops);
    }
}
