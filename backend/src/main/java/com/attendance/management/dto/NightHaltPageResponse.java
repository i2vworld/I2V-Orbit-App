package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

public record NightHaltPageResponse(
        LocalDate startDate,
        LocalDate endDate,
        List<NightHaltRowDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last,
        long employeesWithHalts,
        long totalHaltDays,
        NightHaltFilterOptionsDto options
) {
}
