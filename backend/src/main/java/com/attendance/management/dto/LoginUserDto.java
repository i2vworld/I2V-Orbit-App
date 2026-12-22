package com.attendance.management.dto;

/** Safe user profile returned after successful authentication. */
public record LoginUserDto(
        String id,
        String username,
        String displayName,
        String role,
        String accessToken,
        String tokenType,
        long expiresAt,
        String avatarUrl
) {
}
