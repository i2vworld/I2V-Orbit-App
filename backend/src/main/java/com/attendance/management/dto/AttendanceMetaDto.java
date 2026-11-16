package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

public record AttendanceMetaDto(
        LocalDate minDate,
        LocalDate maxDate,
        LocalDate latestDate,
        long recordCount,
        long employeeCount,
        List<StatusOptionDto> statuses
) {
}
