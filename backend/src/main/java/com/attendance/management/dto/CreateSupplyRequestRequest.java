package com.attendance.management.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Payload for creating an HO Supplies request. */
public record CreateSupplyRequestRequest(
        @NotNull LocalDate requestDate,
        @NotBlank @Size(max = 120) String squad,
        @NotBlank @Size(max = 160) String suppliesType,
        @Size(max = 120) String brand,
        @Min(1) @Max(1_000_000) int totalQty) {
}
