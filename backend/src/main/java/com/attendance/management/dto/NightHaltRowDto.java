package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

public record NightHaltRowDto(
        String userId,
        String employeeName,
        String unitName,
        String squadName,
        String territoryName,
        String fotName,
        long nightHaltDays,
        List<LocalDate> haltDates
) {
}
