package com.attendance.management.dto;

/** Current-password-verified mobile password change. */
public record MobileChangePasswordRequest(
        String currentPassword,
        String newPassword
) {
}
