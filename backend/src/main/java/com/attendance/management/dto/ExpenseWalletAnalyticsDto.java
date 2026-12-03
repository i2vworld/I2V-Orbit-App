package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

/** Wallet-spend breakdown used by the dashboard when card activity exists. */
public record ExpenseWalletAnalyticsDto(
        LocalDate startDate,
        LocalDate endDate,
        long spendCount,
        double totalSpent,
        long activeSpenders,
        long walletCount,
        long untaggedCount,
        double untaggedAmount,
        long noReceiptCount,
        double noReceiptAmount,
        List<Bucket> categories,
        List<Bucket> activities,
        List<Bucket> products,
        List<Bucket> crops,
        List<Bucket> segments,
        List<Bucket> territories,
        List<String> activityTerritoryColumns,
        List<ActivityTerritoryRow> activityByTerritory,
        List<Spender> employees,
        List<StatusBucket> statuses,
        List<DayPoint> trend,
        List<Bucket> pendingCategories) {

    public record Bucket(String label, double amount, long count) {
    }

    public record ActivityTerritoryRow(
            String territory,
            double total,
            long count,
            List<Bucket> activities) {
    }

    public record Spender(
            String employeeId,
            String name,
            String territory,
            double amount,
            long count) {
    }

    public record StatusBucket(String key, String label, long count, double amount) {
    }

    public record DayPoint(String date, double pending, double approved, double rejected, long count) {
    }
}
