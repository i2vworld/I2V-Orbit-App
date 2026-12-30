package com.attendance.management.dto;

import java.util.List;

/** DTOs for the mobile leave approval queue (FT0006). */
public final class MobileLeaveApprovalDto {

    private MobileLeaveApprovalDto() {
    }

    public record ApprovalRow(
            String id,
            String userName,
            String employeeName,
            String roleName,
            String fromDate,
            String toDate,
            String purpose,
            String status,
            String statusLabel,
            String remarks,
            String createdAt) {
    }

    public record ApprovalPage(List<ApprovalRow> content) {
    }

    public record ReviewRequest(String remarks) {
    }
}
