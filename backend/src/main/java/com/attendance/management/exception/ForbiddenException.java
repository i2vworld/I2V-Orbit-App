package com.attendance.management.exception;

/** The authenticated user lacks the feature permission for an operation. */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
