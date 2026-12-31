package com.attendance.management.dto;

/**
 * One generic catalog row for the Admin lookup and geo tables.
 * parent = the parent label (country/unit/squad/territory or lookup category),
 * code = the short code / item id. country/unit/squad are populated for FOT
 * rows so the FOT table can show the complete hierarchy. config/expenseThreshold
 * carry lookup configuration values; tenantId/tenantName carry tenant scope.
 */
public record CatalogRowDto(
        String id,
        String parent,
        String name,
        String code,
        boolean active,
        String country,
        String unit,
        String squad,
        String tenantId,
        String tenantName,
        String config,
        String expenseThreshold
) {

    public CatalogRowDto(String id, String parent, String name, String code, boolean active) {
        this(id, parent, name, code, active, null, null, null, null, null, null, null);
    }

    public CatalogRowDto(
            String id,
            String parent,
            String name,
            String code,
            boolean active,
            String country,
            String unit,
            String squad) {
        this(id, parent, name, code, active, country, unit, squad, null, null, null, null);
    }
}
