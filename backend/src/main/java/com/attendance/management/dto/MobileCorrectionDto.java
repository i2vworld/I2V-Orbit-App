package com.attendance.management.dto;

/** DTOs for the mobile attendance correction submit endpoint (FT0036). */
public final class MobileCorrectionDto {

    private MobileCorrectionDto() {
    }

    public record CreateRequest(String date, String problem) {
    }
}
