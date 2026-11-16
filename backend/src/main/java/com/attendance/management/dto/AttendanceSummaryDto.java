package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Counts are attendance records (employee-days), except employeeCount, which
 * is a count of distinct employees. presentCount includes FullDay, Present,
 * HalfDay and StartedWork; halfDayCount and inProgressCount are subsets of it.
 * Unknown statuses are never reclassified as Present or Absent.
 */
public record AttendanceSummaryDto(
        LocalDate startDate,
        LocalDate endDate,
        long employeeCount,
        long recordCount,
        long presentCount,
        long absentCount,
        long halfDayCount,
        long inProgressCount,
        long notMarkedCount,
        long unknownCount,
        int presentPercent,
        List<StatusCountDto> statusBreakdown
) {
}
