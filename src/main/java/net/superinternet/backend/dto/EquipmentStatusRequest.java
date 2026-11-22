package net.superinternet.backend.dto;

import jakarta.validation.constraints.NotNull;
import net.superinternet.backend.entity.EquipmentStatus;

// connectionApproved is deliberately absent: it is set only when a contract is approved
public record EquipmentStatusRequest(
        @NotNull(message = "Equipment status is required") EquipmentStatus equipmentStatus) {}
