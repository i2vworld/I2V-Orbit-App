package com.attendance.management.repository.projection;

public interface NightHaltRecordProjection {
    String getUserId();

    String getEmployeeName();

    String getUnitName();

    String getSquadName();

    String getTerritoryName();

    String getFotName();

    String getAttendanceDate();

    String getNightHalt();
}
