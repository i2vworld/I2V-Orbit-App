package com.attendance.management.repository.projection;

public interface MetaProjection {
    String getMinDate();

    String getMaxDate();

    Long getRecordCount();

    Long getEmployeeCount();
}
