package com.attendance.management.dto;

import java.util.List;

/** Total pending leave count plus the newest notification rows. */
public record LeaveNotificationResponseDto(
        long count,
        List<LeaveNotificationDto> items
) {
}
