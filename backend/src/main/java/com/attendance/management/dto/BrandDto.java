package com.attendance.management.dto;

/** One brand row for the Admin → Products table. */
public record BrandDto(
        String id,
        String name,
        String category,
        String segment,
        boolean active
) {
}
