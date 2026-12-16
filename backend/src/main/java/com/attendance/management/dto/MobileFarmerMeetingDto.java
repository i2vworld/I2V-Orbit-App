package com.attendance.management.dto;

import java.util.List;

/** DTOs for the shared Farmer Engagement activity form, options and five-photo submission. */
public final class MobileFarmerMeetingDto {

    private MobileFarmerMeetingDto() {
    }

    public record FotOption(
            String id,
            String name,
            String l1Id,
            String l1Name,
            String l2Id,
            String l2Name,
            String l3Id,
            String l3Name,
            String l4Id,
            String l4Name) {
    }

    public record BrandOption(String id, String name) {
    }

    public record CropOption(String id, String name) {
    }

    public record VillageOption(String id, String name, String fotId) {
    }

    public record Options(
            List<FotOption> fots,
            List<BrandOption> brands,
            List<CropOption> crops,
            String fotAssignmentMessage) {
    }

    public record PhotoCaptureMetadata(
            String capturedAt,
            String gpsAcquiredAt,
            double latitude,
            double longitude,
            double accuracyMeters,
            String timeZone,
            int timeZoneOffsetMinutes,
            String utcOffset,
            String localDate,
            String localTime,
            String address,
            String addressStatus,
            String geocodedAt,
            boolean locationMocked,
            int watermarkVersion) {
    }

    public record PhotoInfo(
            String photoId,
            int sequence,
            String originalFileName,
            String storedName,
            String contentType,
            long size,
            String url,
            String uploadedAt,
            PhotoCaptureMetadata capture) {
    }

    public record SubmitResult(String id, String message, int photoCount) {
    }

    public record Detail(
            String id,
            String fotId,
            String fotName,
            String activityDate,
            String brandId,
            String brandName,
            String cropId,
            String cropName,
            String villageId,
            String villageName,
            int farmersCount,
            String remarks,
            List<PhotoInfo> photos,
            String createdBy,
            String tenantId,
            String activityId,
            String activityName,
            String activityCategory) {
    }
}