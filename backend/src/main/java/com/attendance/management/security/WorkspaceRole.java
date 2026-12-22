package com.attendance.management.security;

/** Roles used by the GroundOps workspace, derived from the employee directory. */
public enum WorkspaceRole {
    ADMIN,
    FINANCE,
    OPERATIONS_MANAGER,
    PROJECT_MANAGER,
    SUPERVISOR,
    EMPLOYEE;

    public boolean isManager() {
        return this == ADMIN || this == OPERATIONS_MANAGER || this == SUPERVISOR;
    }

    /** Event advances are approved by the Project Manager or Operations Manager. */
    public boolean isAdvanceApprover() {
        return this == OPERATIONS_MANAGER || this == PROJECT_MANAGER;
    }

    /** Finance disburses approved advances and closes submitted settlements. */
    public boolean isFinance() {
        return this == FINANCE;
    }
}
