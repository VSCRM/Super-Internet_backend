package net.superinternet.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// Email, role and balance are deliberately absent: a profile edit can change only the name and the phone
public record UpdateProfileRequest(
        @NotBlank(message = "Full name is required") @Pattern(regexp = "^[А-ЯІЇЄҐ][а-яіїєґ']+( [А-ЯІЇЄҐ][а-яіїєґ']+)" +
                                                                               "{2}$", message = "Full name must be three capitalized Ukrainian words") String fio,

        @NotBlank(message = "Phone is required") @Pattern(regexp = "^\\+380\\d{9}$", message = "Phone must look like " +
                                                                                                       "+380XXXXXXXXX"
        ) String phone) {}
