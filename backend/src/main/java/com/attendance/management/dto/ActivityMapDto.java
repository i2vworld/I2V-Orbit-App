package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Aggregated activity map payload. Points are grouped into small geographic
 * cells so the browser receives hundreds of bubbles instead of tens of
 * thousands of raw rows.
 */
public record ActivityMapDto(
        LocalDate startDate,
        LocalDate endDate,
        Kpis kpis,
        List<Category> categories,
        List<BreakdownRow> byUnit,
        List<BreakdownRow> bySquad,
        List<BreakdownRow> byTerritory,
        List<BreakdownRow> byBrand,
        List<BreakdownRow> byType,
        List<String> brands,
        List<String> crops,
        List<Point> points
) {

    public record Kpis(
            long activities,
            double reach,
            double expense,
            double costPerFarmer,
            long growers,
            long retailers
    ) {
    }

    public record Category(
            String value,
            long activities,
            double reach,
            double expense
    ) {
    }

    public record BreakdownRow(
            String key,
            long activities,
            double expense,
            double reach,
            double costPerFarmer
    ) {
    }

    public record Point(
            double latitude,
            double longitude,
            long activities,
            double reach,
            double expense,
            String unit,
            String squad,
            String territory,
            String fot,
            String village,
            String type
    ) {
    }
}
