package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

/** Read-only employee expense claim with its recorded approval trail. */
public record ExpenseClaimDto(
        String id,
        String userId,
        String name,
        LocalDate date,
        String unit,
        String squad,
        String territory,
        String activity,
        String type,
        double amount,
        String statusKey,
        String status,
        String remarks,
        List<String> receipts,
        List<ApprovalStep> approvalHistory) {

    public record ApprovalStep(
            String status,
            String approver,
            LocalDate date,
            String remarks) {
    }
}
