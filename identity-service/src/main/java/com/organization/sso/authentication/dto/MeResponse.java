package com.organization.sso.authentication.dto;

import com.organization.sso.mfa.MfaService;
import com.organization.sso.users.dto.UserResponse;

public record MeResponse(UserResponse user, String sessionId, MfaService.MfaStatus mfa) {
}
