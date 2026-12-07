package com.attendance.management.security;

/** Roles used by the GroundOps workspace, derived from the employee directory. */
public enum WorkspaceRole {
    ADMIN,
    OPERATIONS_MANAGER,
    SUPERVISOR,
    EMPLOYEE;

    public boolean isManager() {
        return this == ADMIN || this == OPERATIONS_MANAGER || this == SUPERVISOR;
    }
}
