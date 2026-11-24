package com.attendance.management.dto;

/** Credentials submitted to the Azure-backed login endpoint. */
public record LoginRequest(String username, String password) {
}
