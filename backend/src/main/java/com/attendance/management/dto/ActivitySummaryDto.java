package com.attendance.management.dto;

import java.util.List;

/**
 * Aggregated analysis for the Activity analysis tab. Every figure is computed
 * from the rows that match the filter; no value is invented when the source
 * columns are blank (reach stays 0 for rows without a grower count).
 */
public record ActivitySummaryDto(
        Kpis kpis,
        List<Bucket> byKind,
        List<Bucket> byBrand,
        List<Bucket> bySquad,
        List<Bucket> byMonth
) {

    public record Kpis(
            int activities,
            double reach,
            double expense,
            double costPerReach,
            int brands,
            int types
    ) {
    }

    public record Bucket(
            String key,
            int activities,
            double reach,
            double expense
    ) {
    }
}
