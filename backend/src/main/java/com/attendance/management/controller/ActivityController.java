package com.attendance.management.controller;

import com.attendance.management.dto.ActivityMetaDto;
import com.attendance.management.dto.ActivityMapDto;
import com.attendance.management.dto.ActivitySummaryDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.dto.ActivityDto;
import com.attendance.management.service.ActivityService;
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
import java.util.List;

/**
 * Read-only GET endpoints for the Activities workspace over
 * dbo.GeneralActivities.
 */
@RestController
@RequestMapping("/api/activities")
@Validated
public class ActivityController {

    private final ActivityService activityService;

    public ActivityController(ActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping("/meta")
    public ActivityMetaDto meta() {
        return activityService.meta();
    }

    @GetMapping
    public PageResponse<ActivityDto> activities(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) @Size(max = 120) String unit,
            @RequestParam(required = false) @Size(max = 120) String squad,
            @RequestParam(required = false) @Size(max = 120) String territory,
            @RequestParam(required = false) @Size(max = 120) String fot,
            @RequestParam(required = false) @Size(max = 50) List<String> activityTypes,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "100") @Min(1) @Max(200) int size) {
        return activityService.getActivities(
                startDate, endDate, unit, squad, territory, fot, activityTypes, page, size);
    }

    @GetMapping("/summary")
    public ActivitySummaryDto summary(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) @Size(max = 120) String unit,
            @RequestParam(required = false) @Size(max = 120) String squad,
            @RequestParam(required = false) @Size(max = 120) String territory,
            @RequestParam(required = false) @Size(max = 120) String fot,
            @RequestParam(required = false) @Size(max = 50) List<String> activityTypes) {
        return activityService.summary(
                startDate, endDate, unit, squad, territory, fot, activityTypes);
    }

    @GetMapping("/map")
    public ActivityMapDto map(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) @Size(max = 120) String unit,
            @RequestParam(required = false) @Size(max = 120) String squad,
            @RequestParam(required = false) @Size(max = 120) String territory,
            @RequestParam(required = false) @Size(max = 120) String fot,
            @RequestParam(required = false) @Size(max = 40) String category,
            @RequestParam(required = false) @Size(max = 50) List<String> activityTypes,
            @RequestParam(required = false) @Size(max = 50) List<String> brands,
            @RequestParam(required = false) @Size(max = 50) List<String> crops) {
        return activityService.map(
                startDate, endDate, unit, squad, territory, fot,
                category, activityTypes, brands, crops);
    }
}
