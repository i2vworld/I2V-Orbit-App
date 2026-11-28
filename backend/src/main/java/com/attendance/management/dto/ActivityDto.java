package com.attendance.management.dto;

import java.util.List;

/**
 * One activity row for the Activities feed. Photos holds the full image URLs
 * captured in dbo.GeneralActivities (empty when the row has no photo).
 */
public record ActivityDto(
        String id,
        String kind,
        String activityDate,
        String unit,
        String squad,
        String territory,
        String fot,
        String village,
        int growers,
        String remarks,
        String officerId,
        String officerName,
        List<String> photos,
        String latitude,
        String longitude,
        String address,
        double expense,
        List<String> brands,
        List<String> crops,
        String createdDate,
        int rating
) {
}
