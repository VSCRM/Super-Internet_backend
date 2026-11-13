package net.superinternet.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// No role field on purpose: every self-registered account is a CLIENT.
public record RegisterRequest(
        @NotBlank(message = "Email is required") @Size(max = 255, message = "Email is too long") @Pattern(regexp =
                                                                                                                  "^[^\\s@]+@(gmail|ukr|yahoo|outlook|meta)\\.(com|ua|net)$", flags = Pattern.Flag.CASE_INSENSITIVE, message = "Email must use a supported provider (gmail, ukr, yahoo, outlook, meta)") String email,

        @NotBlank(message = "Phone is required") @Pattern(regexp = "^\\+380\\d{9}$", message = "Phone must look like "
                                                                                                       +
                                                                                                       "+380XXXXXXXXX"
        ) String phone,

        @NotBlank(message = "Full name is required") @Pattern(regexp =
                                                                      "^[А-ЯІЇЄҐ][а-яіїєґ']+( [А-ЯІЇЄҐ][а-яіїєґ']+)" + "{2}$", message = "Full name must be three capitalized Ukrainian words") String fio,

        // BCrypt only uses the first 72 bytes, so longer passwords are rejected
        @NotBlank(message = "Password is required") @Pattern(regexp = "^(?=.*\\d)(?=.*[A-ZА-ЯІЇЄҐ]).{6,72}$",
                message = "Password needs 6-72 characters, a digit and an uppercase letter") String password) {}
