package com.attendance.management.dto;

import java.util.List;

/** Monthly or YTD spend report from dbo.ExpenseTracker. */
public record ExpenseReportDto(
        int year,
        Integer month,
        boolean ytd,
        String periodLabel,
        double totalSpend,
        long rowCount,
        long squadCount,
        long territoryCount,
        List<Bucket> categories,
        List<Bucket> segments,
        List<Bucket> squads,
        List<Bucket> territories,
        List<Bucket> particulars,
        List<Bucket> vendors) {

    public record Bucket(String label, double amount, long rows) {
    }
}
