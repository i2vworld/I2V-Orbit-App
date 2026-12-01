package com.organization.sso.users.dto;

import com.organization.sso.users.AccountStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String username,
        String email,
        String mobileNumber,
        String firstName,
        String lastName,
        String displayName,
        String employeeCode,
        String department,
        String designation,
        AccountStatus status,
        boolean accountLocked,
        boolean emailVerified,
        boolean mobileVerified,
        boolean mfaEnabled,
        boolean passwordResetRequired,
        OffsetDateTime lastLoginAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<String> roles) {
}
