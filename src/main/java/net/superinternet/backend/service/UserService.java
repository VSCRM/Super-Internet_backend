package net.superinternet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.dto.SetPasswordRequest;
import net.superinternet.backend.dto.UpdateProfileRequest;
import net.superinternet.backend.dto.UserResponse;
import net.superinternet.backend.entity.EquipmentStatus;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.error.EquipmentNotAssignedException;
import net.superinternet.backend.error.ProtectedAccountException;
import net.superinternet.backend.error.UserNotFoundException;
import net.superinternet.backend.error.WrongPasswordException;
import net.superinternet.backend.repository.ContractRepository;
import net.superinternet.backend.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Log4j2
@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository users;
    private final ContractRepository contracts;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public List<UserResponse> list(Role role) {
        List<User> found = role == null ? users.findAll(): users.findAllByRole(role);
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

    @Transactional
    public UserResponse updateProfile(Long id, UpdateProfileRequest request) {
        User user = users.findById(id).orElseThrow(UserNotFoundException::new);
        user.setFio(request.fio());
        user.setPhone(request.phone());
        // The contract keeps its own copy of the contact data, so keep it in step with the profile
        contracts.findByUserId(id).ifPresent(contract -> {
            contract.setFio(request.fio());
            contract.setPhone(request.phone());
        });
        log.info("Profile of user id={} updated", id);
        return UserResponse.from(user);
    }

    // A Google-only account has no password yet and can simply create one; otherwise the current one is required
    @Transactional
    public void setPassword(Long id, SetPasswordRequest request) {
        User user = users.findById(id).orElseThrow(UserNotFoundException::new);
        if (user.getPasswordHash() != null) {
            String current = request.currentPassword();
            if (current == null || !passwordEncoder.matches(current, user.getPasswordHash()))
                throw new WrongPasswordException();
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        log.info("Password set for user id={}", id);
    }

    // Contract, chat thread, recovery code and ledger rows go with the user (ON DELETE CASCADE). The chat messages
    // that a deleted staff member wrote stay in the clients' threads with sender_id = NULL
    @Transactional
    public void delete(Long id) {
        User user = users.findById(id).orElseThrow(UserNotFoundException::new);
        // Admins are protected: nobody can lock the system out of its last administrator
        if (user.getRole() == Role.ADMIN)
            throw new ProtectedAccountException();

        users.delete(user);
        log.info("Account id={} ({}) deleted", id, user.getRole());
    }
}
