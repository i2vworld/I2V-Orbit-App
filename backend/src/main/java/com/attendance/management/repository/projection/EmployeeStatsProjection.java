package com.attendance.management.repository.projection;

/**
 * One aggregated employee row for the HR/Admin attendance stats view.
 *
 * presentDays/fullDays/nightHalts are counts of DISTINCT attendance dates, so
 * duplicate employee/day rows in the legacy export are not double counted.
 */
public interface EmployeeStatsProjection {
    String getUserId();

    String getEmployeeName();

    String getUnitName();

    String getSquadName();

    String getTerritoryName();

    String getFotName();

    String getCountryName();

    Long getPresentDays();

    Long getFullDays();

    Long getNightHalts();
}
