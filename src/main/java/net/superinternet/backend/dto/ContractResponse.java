package net.superinternet.backend.dto;

import net.superinternet.backend.entity.Contract;
import net.superinternet.backend.entity.ContractStatus;
import net.superinternet.backend.entity.ServiceType;

import java.time.Instant;
import java.util.UUID;

public record ContractResponse(UUID id, Long userId, String fio, String phone, String email, String address,
                               ServiceType serviceType, String equipmentId, ContractStatus status, Instant createdAt) {
    public static ContractResponse from(Contract c) {
        return new ContractResponse(c.getId(), c.getUser().getId(), c.getFio(), c.getPhone(), c.getEmail(),
                c.getAddress(), c.getServiceType(), c.getEquipmentId(), c.getStatus(), c.getCreatedAt());
    }
}
