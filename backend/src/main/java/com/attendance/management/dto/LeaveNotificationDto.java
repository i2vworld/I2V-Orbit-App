package com.attendance.management.dto;

import java.time.LocalDate;

/** Actionable leave notification shown in the global workspace bell. */
public record LeaveNotificationDto(
        String id,
        String leaveId,
        String typeKey,
        String typeLabel,
        String requester,
        String requesterId,
        LocalDate date,
        String sortAt,
        String statusLabel,
        boolean actionable
) {
}
