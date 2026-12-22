package com.attendance.management.dto;

import java.time.LocalDate;

/** HO Supplies request row shown in the Request Supplies table. */
public record SupplyRequestDto(
        Long id,
        LocalDate requestDate,
        String squad,
        String suppliesType,
        String brand,
        int totalQty,
        String status,
        String requestedBy) {
}
