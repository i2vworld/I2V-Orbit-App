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
        String roleName,
        long nightHaltDays,
        List<LocalDate> haltDates
) {
}
