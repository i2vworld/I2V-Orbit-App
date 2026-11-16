package com.attendance.management.dto;

import java.util.List;

public record CorrectionPageResponse(
        List<CorrectionDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last,
        CorrectionStatsDto stats,
        CorrectionFilterOptionsDto options
) {
}
