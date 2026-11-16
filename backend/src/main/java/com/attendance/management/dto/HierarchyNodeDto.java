package com.attendance.management.dto;

/**
 * A Unit/Squad/Territory with counts for the selected date range.
 *
 * employeeCount is a count of distinct employees with at least one matching
 * attendance record. presentCount and absentCount are record (employee-day)
 * counts, because over a date range one employee can have several statuses.
 * locationCount is the number of distinct lower-level locations behind the
 * node: territories for a unit/squad and beats (FOT) for a territory. The UI
 * shows it as the map-pin badge.
 */
public record HierarchyNodeDto(
        String id,
        String name,
        long employeeCount,
        long presentCount,
        long absentCount,
        long recordCount,
        int presentPercent,
        long locationCount
) {
}
