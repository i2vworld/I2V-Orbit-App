package com.attendance.management.exception;

/** An attendance action conflicts with the persisted state for the user. */
public class AttendanceConflictException extends RuntimeException {

    public AttendanceConflictException(String message) {
        super(message);
    }
}
