package com.attendance.management.dto;

import java.time.LocalDate;

public record CorrectionDto(
        String id,
        String squadName,
        String territoryName,
        String fotName,
        String requesterName,
        String requesterId,
        String reason,
        LocalDate correctionDate,
        String approvedByName,
        String approvedById,
        String status,
        LocalDate createdDate,
        String sortAt
) {
}
