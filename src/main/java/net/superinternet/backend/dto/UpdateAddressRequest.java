package net.superinternet.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// A client can change only the connection address of the own contract
public record UpdateAddressRequest(
        @NotBlank(message = "Address is required")
        @Size(max = 500, message = "Address is too long") String address) {}
