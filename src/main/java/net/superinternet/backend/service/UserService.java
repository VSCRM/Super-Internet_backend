package net.superinternet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.dto.UserResponse;
import net.superinternet.backend.entity.EquipmentStatus;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.error.EquipmentNotAssignedException;
import net.superinternet.backend.error.UserNotFoundException;
import net.superinternet.backend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Log4j2
@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository users;

    @Transactional(readOnly = true)
    public List<UserResponse> list(Role role) {
        List<User> found = role == null ? users.findAll() : users.findAllByRole(role);
        return found.stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return users.findById(id).map(UserResponse::from).orElseThrow(UserNotFoundException::new);
    }

    @Transactional
    public UserResponse updateEquipmentStatus(Long id, EquipmentStatus status) {
        User user = users.findById(id).filter(u -> u.getRole() == Role.CLIENT).orElseThrow(UserNotFoundException::new);
        if (!user.isConnectionApproved())
            throw new EquipmentNotAssignedException();

        user.setEquipmentStatus(status);
        log.info("Equipment of user id={} set to {}", id, status);
        return UserResponse.from(user);
    }
}
