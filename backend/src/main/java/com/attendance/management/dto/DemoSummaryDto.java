package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Read-only Demo workspace summary. Brand/product names come from the demo
 * JsonData payload because the flat brand columns are blank in this export.
 */
public record DemoSummaryDto(
        LocalDate startDate,
        LocalDate endDate,
        Kpis kpis,
        List<StatusCount> statuses,
        List<Bucket> byBrand,
        List<Bucket> byCrop,
        List<Bucket> byUnit,
        List<Bucket> bySquad,
        List<Bucket> byTerritory,
        List<Bucket> byFot,
        List<ProductRow> products,
        List<CropRow> cropRows,
        List<GrowerRow> growers,
        List<DemoRow> demos,
        List<GeoOption> geo,
        List<String> brands,
        List<String> cropOptions
) {

    public record Kpis(
            long totalDemos,
            long cpDemos,
            long seedDemos,
            long growers,
            long fots,
            long brands,
            long rated,
            long good,
            int goodPercent
    ) {
    }

    public record StatusCount(String key, String label, long count) {
    }

    public record Bucket(String key, long count) {
    }

    public record ProductRow(
            String product,
            long demos,
            double acres,
            long growers,
            long good,
            long average,
            long bad,
            long pending,
            int goodPercent
    ) {
    }

    public record CropRow(
            String crop,
            long demos,
            double acres,
            long growers,
            long good,
            long average,
            long bad,
            long pending,
            int goodPercent
    ) {
    }

    public record GrowerRow(
            String key,
            String name,
            String mobile,
            String village,
            String fot,
            long demos,
            double acres,
            String brands,
            String crops
    ) {
    }

    public record DemoRow(
            String id,
            String source,
            String farmer,
            String mobile,
            String product,
            String crop,
            String quantity,
            String date,
            String status,
            String efficacy,
            double acres,
            String village,
            String unit,
            String squad,
            String territory,
            String fot
    ) {
    }

    public record GeoOption(
            String unit,
            String squad,
            String territory,
            String fot
    ) {
    }
}
