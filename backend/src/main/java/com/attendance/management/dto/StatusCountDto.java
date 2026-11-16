package com.attendance.management.dto;

public record StatusCountDto(
        String value,
        String label,
        String category,
        long count
) {
}
