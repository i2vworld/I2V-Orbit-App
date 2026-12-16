package com.attendance.management.dto;

/** One role row for the Admin -> Roles section (dbo.Role). */
public record RoleDto(
        String id,
        String roleId,
        String name,
        String geoLevel,
        boolean active,
        long employeeCount,
        String tenantId,
        String tenantName
) {

    public RoleDto(String id,
                   String roleId,
                   String name,
                   String geoLevel,
                   boolean active,
                   long employeeCount) {
        this(id, roleId, name, geoLevel, active, employeeCount, null, null);
    }
}
