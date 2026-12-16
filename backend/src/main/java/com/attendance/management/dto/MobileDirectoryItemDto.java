package com.attendance.management.dto;

/** One dealer/farmer row for the authenticated mobile directory. */
public record MobileDirectoryItemDto(
        String id,
        String code,
        String name,
        String type,
        String mobile,
        String unitName,
        String squadName,
        String territoryName,
        String fotName,
        boolean active,
        String createdBy
) {
}
