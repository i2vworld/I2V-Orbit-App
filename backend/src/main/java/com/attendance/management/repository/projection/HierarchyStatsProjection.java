package com.attendance.management.repository.projection;

public interface HierarchyStatsProjection {
    String getId();

    Long getEmployeeCount();

    Long getPresentCount();

    Long getAbsentCount();

    Long getRecordCount();

    Long getLocationCount();
}
