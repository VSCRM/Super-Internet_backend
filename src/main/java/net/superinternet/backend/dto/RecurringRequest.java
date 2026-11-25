package net.superinternet.backend.dto;

import jakarta.validation.constraints.NotNull;

// Boolean (not boolean) on purpose: a missing field must be rejected instead of silently turning the payment off
public record RecurringRequest(@NotNull(message = "Recurring flag is required") Boolean recurring) {}
