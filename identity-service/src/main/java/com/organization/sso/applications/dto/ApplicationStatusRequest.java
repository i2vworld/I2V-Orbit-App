package com.organization.sso.applications.dto;

import com.organization.sso.applications.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record ApplicationStatusRequest(@NotNull ApplicationStatus status) {
}
