package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

/** Filtered expense-tracker view for month, territory, FOT and activity reports. */
public record ExpenseAnalyticsDto(
        LocalDate startDate,
        LocalDate endDate,
        String view,
        long totalRows,
        double totalAmount,
        List<String> units,
        List<String> squads,
        List<String> territories,
        List<String> fots,
        List<Bucket> groups,
        List<SpendLine> rows) {

    public record Bucket(String label, double amount, long rows) {
    }

    public record SpendLine(
            LocalDate date,
            String category,
            String segment,
            String unit,
            String squad,
            String territory,
            String fot,
            String activity,
            String product,
            String crop,
            String vendor,
            double amount) {
    }
}
