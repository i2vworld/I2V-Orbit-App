package com.attendance.management.dto;

import java.util.List;

/**
 * All-time metadata for the Activities workspace. The source table stores
 * brands and crops only when they were captured, so both option lists can be
 * empty in this database.
 */
public record ActivityMetaDto(
        String latestDate,
        long totalRecords,
        List<String> activityTypes,
        List<String> brands,
        List<String> crops
) {
}
