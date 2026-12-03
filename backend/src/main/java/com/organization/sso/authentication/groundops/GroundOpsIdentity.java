package com.organization.sso.authentication.groundops;

public record GroundOpsIdentity(
        String externalId,
        String username,
        String firstName,
        String lastName,
        String email,
        String mobile,
        String roleId,
        String roleName,
        String employeeCode,
        String l1Id,
        String l1Name,
        String l2Id,
        String l2Name,
        String l3Id,
        String l3Name,
        String l4Id,
        String l4Name,
        String l5Id,
        String l5Name,
        String tenantId,
        String tenantName,
        boolean active,
        String passwordFormat) {
}
