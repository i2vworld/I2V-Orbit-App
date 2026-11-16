package com.attendance.management.dto;

import java.time.LocalDate;

public record LeaveDto(
        String id,
        String userId,
        String employeeName,
        String roleName,
        String unitName,
        String squadName,
        String territoryName,
        String fotName,
        LocalDate fromDate,
        LocalDate toDate,
        int leaveDays,
        String purpose,
        String approvedById,
        String approvedByName,
        LocalDate approvedDate,
        int statusCode,
        String statusLabel,
        String remarks,
        String approvalRemarks
) {
}
