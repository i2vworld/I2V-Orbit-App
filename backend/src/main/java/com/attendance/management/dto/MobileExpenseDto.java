package com.attendance.management.dto;

import java.util.List;

/** DTOs for the mobile expense claim detail, settings, submit and review endpoints. */
public final class MobileExpenseDto {

    private MobileExpenseDto() {
    }

    public record Settings(
            int addWindowDays,
            int editWindowDays,
            int maxBillPhotos,
            int billRequiredFrom) {
    }

    public record ExpenseItem(
            String expenseTypeId,
            String expenseType,
            String expenseSubTypeId,
            String expenseSubType,
            double amount,
            List<String> proofs) {
    }

    public record ActivityInfo(
            String activityLocalId,
            String activityType,
            String activityName,
            String crop,
            String brand,
            String date,
            String village,
            String acres,
            String farmersCount,
            String remarks) {
    }

    public record ApprovalStep(
            String status,
            String statusLabel,
            String approvedBy,
            String approvedDate,
            String remarks) {
    }

    public record Detail(
            String id,
            String userName,
            String employeeName,
            String expenseType,
            String amount,
            String claimedOn,
            String status,
            String statusLabel,
            String remarks,
            String supervisorUserName,
            List<ExpenseItem> items,
            List<String> proofs,
            ActivityInfo activity,
            List<ApprovalStep> approvalHistory,
            String approvalRemarks,
            boolean canApprove,
            boolean canEdit,
            String editWindowEndsOn) {
    }

    public record ReviewRequest(String remarks) {
    }
}
