package net.superinternet.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record VerifyCodeRequest(@NotBlank(message = "Email is required") @Size(max = 255) String email,
                                @NotBlank(message = "Code is required") @Pattern(regexp = "^\\d{6}$", message = "Code must be 6 digits") String code) {}
