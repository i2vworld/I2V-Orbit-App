package com.attendance.management.repository.projection;

/**
 * One aggregated employee row for the admin user directory.
 *
 * firstDate/lastDate are the earliest/latest attendance dates for the employee
 * (ISO text from the legacy table), and recordCount is the number of rows.
 */
public interface UserDirectoryProjection {
    String getUserId();

    String getEmployeeName();

    String getCountryName();

    String getUnitName();

    String getSquadName();

    String getFirstDate();

    String getLastDate();

    Long getRecordCount();
}
