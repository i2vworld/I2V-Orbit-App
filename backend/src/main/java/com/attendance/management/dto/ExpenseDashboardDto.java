package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Read-only expense overview combining the two source tables:
 * dbo.Expense (employee reimbursement claims and approvals) and
 * dbo.ExpenseTracker (monthly tracked field spend).
 */
public record ExpenseDashboardDto(
        LocalDate startDate,
        LocalDate endDate,
        LocalDate earliestClaimDate,
        LocalDate latestClaimDate,
        LocalDate earliestSpendDate,
        LocalDate latestSpendDate,
        ClaimSummary claims,
        SpendSummary spend,
        List<MonthPoint> monthlyTrend,
        List<Bucket> categories,
        List<Bucket> activities,
        List<Bucket> products,
        List<Bucket> crops,
        List<Bucket> segments,
        List<Bucket> territories,
        List<String> activityTerritoryColumns,
        List<ActivityTerritoryRow> activityByTerritory,
        List<StatusBucket> statuses,
        List<Spender> topSpenders,
        List<ClaimRow> recentClaims) {

    public record ClaimSummary(
            long count,
            double total,
            long pendingCount,
            double pending,
            long approvedCount,
            double approved,
            long rejectedCount,
            double rejected,
            double average,
            long activeSpenders) {
    }

    public record SpendSummary(
            double total,
            long rows,
            long categories,
            long segments,
            long territories,
            double averageLine) {
    }

    /** Both series are in INR; the client can switch between them. */
    public record MonthPoint(String month, double spend, double claims, long claimCount) {
    }

    public record Bucket(String label, double amount, long count) {
    }

    public record ActivityTerritoryRow(
            String territory,
            double total,
            long count,
            List<Bucket> activities) {
    }

    public record StatusBucket(String key, String label, long count, double amount) {
    }

    public record Spender(
            String userId,
            String name,
            String territory,
            double amount,
            long count) {
    }

    public record ClaimRow(
            String id,
            String userId,
            String name,
            LocalDate date,
            String type,
            double amount,
            String statusKey,
            String status) {
    }
}
