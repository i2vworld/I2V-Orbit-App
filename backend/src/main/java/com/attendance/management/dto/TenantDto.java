package com.attendance.management.dto;

/** Tenant registry row used by Admin feature/module forms and mobile RBAC. */
public record TenantDto(
        String id,
        String tenantId,
        String tenantName
) {
}
