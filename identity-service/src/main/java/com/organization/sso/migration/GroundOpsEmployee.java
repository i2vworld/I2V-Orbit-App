package com.organization.sso.migration;

public record GroundOpsEmployee(
        String externalId,
        String username,
        String firstName,
        String lastName,
        String mobile,
        String roleName,
        String activeValue,
        String employeeCode,
        String unitName,
        String squadName,
        String territoryName,
        String fotName,
        String dateOfJoining,
        String dateOfResign,
        boolean hasPassword) {

    public boolean isActive() {
        if (activeValue == null) {
            return false;
        }
        String normalized = activeValue.trim();
        return normalized.equals("1")
                || normalized.equalsIgnoreCase("true")
                || normalized.equalsIgnoreCase("yes");
    }
}
