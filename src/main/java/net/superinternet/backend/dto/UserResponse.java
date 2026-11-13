package net.superinternet.backend.dto;

import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;

public record UserResponse(Long id, String email, Role role, String fio, String phone) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getRole(), user.getFio(), user.getPhone());
    }
}
