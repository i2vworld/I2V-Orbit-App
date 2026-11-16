package com.attendance.management.dto;

public record CorrectionStatsDto(
        long total,
        long newCount,
        long completedCount
) {
}
