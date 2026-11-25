package net.superinternet.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Staff correction of the contact data. No serviceType, status or equipmentId on purpose:
// the tariff and the hardware identifier are not corrected this way
public record UpdateContractRequest(
        @NotBlank(message = "Full name is required")
        @Pattern(regexp = "^[А-ЯІЇЄҐ][а-яіїєґ']+( [А-ЯІЇЄҐ][а-яіїєґ']+){2}$",
                message = "Full name must be three capitalized Ukrainian words") String fio,

        @NotBlank(message = "Phone is required")
        @Pattern(regexp = "^\\+380\\d{9}$", message = "Phone must look like +380XXXXXXXXX") String phone,

        @NotBlank(message = "Email is required")
        @Email(message = "Email is invalid")
        @Size(max = 255, message = "Email is too long") String email,

        @NotBlank(message = "Address is required")
        @Size(max = 500, message = "Address is too long") String address) {}
