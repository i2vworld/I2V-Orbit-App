package com.attendance.management.dto;

import java.util.List;

/** DTOs for the mobile grievance workspace (FT0100). */
public final class MobileGrievanceDto {

    private MobileGrievanceDto() {
    }

    public record GrievanceRow(
            String id,
            String category,
            String subject,
            String description,
            String priority,
            String status,
            String statusLabel,
            String resolutionRemarks,
            String createdAt,
            String updatedAt) {
    }

    public record GrievancePage(List<GrievanceRow> content) {
    }

    public record GrievanceCreateRequest(
            String category,
            String subject,
            String description,
            String priority) {
    }
}
