package com.attendance.management.dto;

import java.util.List;

/** DTOs for the mobile feature workspace (demos, expenses, activities, leaves). */
public final class MobileWorkspaceDto {

    private MobileWorkspaceDto() {
    }

    public record DemoMetrics(long demos, long observations, long fieldDays, double expense) {
    }

    public record DemoRow(
            String id,
            String farmerName,
            String farmerMobile,
            String crop,
            String brand,
            String demoDate,
            String status,
            String village,
            String acres,
            String expense,
            String createdBy) {
    }

    public record DemoPage(String source, DemoMetrics metrics, List<DemoRow> content) {
    }

    public record DemoCreateRequest(
            String source,
            String farmerName,
            String farmerMobile,
            String crop,
            String brand,
            String acres,
            String demoDate,
            String remarks) {
    }

    public record ExpenseRow(
            String id,
            String userName,
            String employeeName,
            String expenseType,
            String amount,
            String claimedOn,
            String status,
            String statusLabel,
            String remarks) {
    }

    public record ExpensePage(String tab, List<ExpenseRow> content) {
    }

    public record ExpenseSubTypeOption(String id, String name) {
    }

    public record ExpenseTypeOption(String id, String name, List<ExpenseSubTypeOption> subTypes) {
    }

    public record ExpenseCreateRequest(
            String expenseType,
            String expenseTypeId,
            String expenseSubTypeId,
            String amount,
            String expenseDate,
            String remarks,
            String activityId) {
    }

    public record ActivityCreateRequest(
            String activityType,
            String categoryId,
            String categoryCode,
            String categoryName,
            String itemId,
            String itemCode,
            String itemName,
            String farmerName,
            String farmerMobile,
            String crop,
            String brand,
            String remarks) {
    }

    public record LeaveCreateRequest(
            String fromDate,
            String toDate,
            String purpose,
            String remarks) {
    }

    public record MutationResult(String id, String message) {
    }
}