package net.superinternet.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RecoveryRequest(@NotBlank(message = "Email is required") @Size(max = 255) String email) {}
