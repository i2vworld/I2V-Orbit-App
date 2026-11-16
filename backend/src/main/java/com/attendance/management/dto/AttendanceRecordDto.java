package com.attendance.management.dto;

import java.time.LocalDate;

public record AttendanceRecordDto(
        String id,
        String employeeId,
        String employeeName,
        LocalDate attendanceDate,
        String status,
        String statusLabel,
        String statusCategory,
        String punchInTime,
        String punchOutTime,
        String duration,
        String unitId,
        String unitName,
        String squadId,
        String squadName,
        String territoryId,
        String territoryName,
        String countryId,
        String countryName,
        String fotId,
        String fotName,
        String punchInLatitude,
        String punchInLongitude,
        String punchOutLatitude,
        String punchOutLongitude
) {
}
