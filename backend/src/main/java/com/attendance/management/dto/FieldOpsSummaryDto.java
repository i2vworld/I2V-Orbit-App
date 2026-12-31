package com.attendance.management.dto;

/**
 * Compact Field Operations summary for the selected reporting period.
 * Active regions and field staff are counted from dbo.GeneralActivities.
 */
public record FieldOpsSummaryDto(
        String startDate,
        String endDate,
        long activeRegions,
        long fieldStaff
) {
}
