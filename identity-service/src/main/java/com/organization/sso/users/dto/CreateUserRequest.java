package com.organization.sso.users.dto;

import com.organization.sso.users.AccountStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank
        @Size(min = 3, max = 100)
        @Pattern(regexp = "^[A-Za-z0-9._@-]+$",
                message = "Username may contain letters, numbers, dot, underscore, at sign and hyphen.")
        String username,

        @Email
        @Size(max = 320)
        String email,

        @Size(max = 20)
        String mobileNumber,

        @Size(max = 150)
        String firstName,

        @Size(max = 150)
        String lastName,

        @Size(max = 200)
        String displayName,

        @Size(max = 100)
        String employeeCode,

        @Size(max = 150)
        String department,

        @Size(max = 150)
        String designation,

        @Size(max = 128)
        String temporaryPassword,

        AccountStatus status) {
}
