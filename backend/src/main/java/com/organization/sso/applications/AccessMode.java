package com.organization.sso.applications;

/**
 * Controls who may receive an authorization code for a registered application.
 */
public enum AccessMode {
    /** Only GroundOps Admin/Administrator roles (used by the attendance workspace). */
    ADMIN_ONLY,
    /** Any active employee in the central directory. */
    ALL_EMPLOYEES,
    /** Only users with an ACTIVE sso_user_application_access grant. */
    SELECTED_EMPLOYEES
}
