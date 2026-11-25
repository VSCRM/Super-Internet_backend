package net.superinternet.backend.dto;

import net.superinternet.backend.entity.EquipmentStatus;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;

import java.math.BigDecimal;
import java.time.Instant;

public record UserResponse(
        Long id,
        String email,
        Role role,
        String fio,
        String phone,
        BigDecimal balance,
        Instant lastPaymentDate,
        boolean recurring,
        int unreadMessages,
        EquipmentStatus equipmentStatus,
        boolean connectionApproved,
        boolean hasPassword) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getRole(), user.getFio(), user.getPhone(),
                user.getBalance(), user.getLastPaymentDate(), user.isRecurring(), user.getUnreadMessages(),
                user.getEquipmentStatus(), user.isConnectionApproved(), user.getPasswordHash() != null);
    }
}
