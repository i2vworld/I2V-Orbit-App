package com.attendance.management.exception;

public class AuthenticationConfigurationException extends RuntimeException {
    public AuthenticationConfigurationException() {
        super("JWT signing is not configured. Set AUTH_JWT_SECRET before using the API.");
    }
}
