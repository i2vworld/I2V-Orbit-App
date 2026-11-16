package com.attendance.management.dto;

public record LeaveStatsDto(
        long total,
        long notApprovedCount,
        long supervisorApprovedCount,
        long omApprovedCount,
        long financeApprovedCount,
        long rejectedCount
) {
}
