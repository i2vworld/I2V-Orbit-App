package com.attendance.management.repository.projection;

/** Raw (employee, stored kilometre text) pair summed by the stats service. */
public interface KilometresProjection {
    String getUserId();

    String getKilometres();
}
