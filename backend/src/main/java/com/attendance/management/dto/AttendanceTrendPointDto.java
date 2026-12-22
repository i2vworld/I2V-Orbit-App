package com.attendance.management.dto;

/**
 * One day of attendance totals for the Home dashboard trend chart. Values are
 * computed from dbo.Attendence with one result per employee per day, so the
 * employee, present, absent and not-marked counts share the same denominator.
 * recordCount is the deduplicated daily employee count kept for compatibility
 * with existing consumers.
 */
public record AttendanceTrendPointDto(
        String date,
        long employeeCount,
        long recordCount,
        long presentCount,
        long absentCount,
        long notMarkedCount,
        int presentPercent
) {
}
