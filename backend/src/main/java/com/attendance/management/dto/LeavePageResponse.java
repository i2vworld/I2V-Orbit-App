package com.attendance.management.dto;

import java.util.List;

public record LeavePageResponse(
        List<LeaveDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last,
        LeaveStatsDto stats,
        LeaveFilterOptionsDto options
) {
}
