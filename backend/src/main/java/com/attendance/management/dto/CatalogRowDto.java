package com.attendance.management.dto;

/**
 * One generic catalog row for the Admin lookup and geo tables.
 * parent = the parent label (country/unit/squad/territory or lookup category),
 * code = the short code / item id.
 */
public record CatalogRowDto(
        String id,
        String parent,
        String name,
        String code,
        boolean active
) {
}
