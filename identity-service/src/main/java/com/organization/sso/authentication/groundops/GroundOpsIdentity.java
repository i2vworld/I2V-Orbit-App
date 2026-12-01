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
        String unitName,
        boolean active,
        String passwordFormat) {
}
