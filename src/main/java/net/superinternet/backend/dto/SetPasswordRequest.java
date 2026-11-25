package net.superinternet.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// currentPassword is needed only when the account already has a password (not for a Google-only account)
public record SetPasswordRequest(
        @Size(max = 72, message = "Password is too long") String currentPassword,

        @NotBlank(message = "Password is required") @Pattern(regexp = "^(?=.*\\d)(?=.*[A-ZА-ЯІЇЄҐ]).{6,72}$",
                message = "Password needs 6-72 characters, a digit and an uppercase letter") String newPassword) {}
