package com.attendance.management.repository.projection;

public interface StatusCountProjection {
    String getStatus();

    Long getRecordCount();
}
