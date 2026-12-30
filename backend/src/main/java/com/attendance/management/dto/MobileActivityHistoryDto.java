package com.attendance.management.dto;

import java.util.List;

/** DTOs for the current-user activity history (FT0028). */
public final class MobileActivityHistoryDto {

    private MobileActivityHistoryDto() {
    }

    public record ActivityHistoryRow(
            String id,
            String localId,
            String categoryName,
            String activityName,
            String farmerName,
            String farmerMobile,
            String crop,
            String brand,
            String village,
            Integer farmersCount,
            String remarks,
            String status,
            String activityDate,
            String createdAt,
            boolean hasPhotos,
            boolean expenseLinked) {
    }

    public record ActivityHistoryPage(List<ActivityHistoryRow> content) {
    }
}
