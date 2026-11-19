package com.attendance.management.dto;

/** Minimal username-to-role mapping used to enrich Attendance employee rows. */
public record AttendanceUserRoleDto(String userId, String roleName) {
}
