package net.superinternet.backend.dto;

import jakarta.validation.constraints.*;
import net.superinternet.backend.entity.ServiceType;

// No status or equipmentId on purpose: the server owns both
public record CreateContractRequest(
        @NotBlank(message = "Full name is required") @Pattern(regexp =
                                                                      "^[А-ЯІЇЄҐ][а-яіїєґ']+( [А-ЯІЇЄҐ][а-яіїєґ']+)" + "{2}$", message = "Full name must be three capitalized Ukrainian words") String fio,
        @NotBlank(message = "Phone is required") @Pattern(regexp = "^\\+380\\d{9}$", message = "Phone must look like "
                                                                                                       +
                                                                                                       "+380XXXXXXXXX"
        ) String phone,
        @NotBlank(message = "Email is required") @Email(message = "Email is invalid") @Size(max = 255, message =
                                                                                                               "Email is too long") String email,
        @NotBlank(message = "Address is required") @Size(max = 500, message = "Address is too long") String address,
        @NotNull(message = "Service type is required") ServiceType serviceType) {}
