package com.organization.sso.users.dto;

import java.util.UUID;

public record TemporaryPasswordResponse(UUID userId, String temporaryPassword, boolean mustChangePassword) {
}
