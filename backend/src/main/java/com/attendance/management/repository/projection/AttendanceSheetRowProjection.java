package com.attendance.management.repository.projection;

/**
 * Raw attendance row needed to build the HR monthly attendance sheet.
 * One employee can have more than one legacy row on the same date, so the
 * service resolves duplicates by status priority before drawing the matrix.
 */
public interface AttendanceSheetRowProjection {
    String getUserId();

    String getEmployeeName();

    String getAttendanceDate();

    String getAttendanceStatus();

    String getNightHalt();

    String getApprovedKilometers();

    String getUnitName();

    String getSquadName();

    String getTerritoryName();

    String getFotName();
}
