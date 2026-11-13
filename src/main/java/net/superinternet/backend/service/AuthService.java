package net.superinternet.backend.service;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.config.JwtProperties;
import net.superinternet.backend.dto.AuthResponse;
import net.superinternet.backend.dto.RegisterRequest;
import net.superinternet.backend.dto.UserResponse;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.error.DuplicateEmailException;
import net.superinternet.backend.repository.UserRepository;
import net.superinternet.backend.security.JwtService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Log4j2
@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new DuplicateEmailException();
        }

        User user = new User();
        user.setEmail(email);
        user.setPhone(request.phone());
        user.setFio(request.fio());
        user.setRole(Role.CLIENT);
        user.setPasswordHash(passwordEncoder.encode(request.password()));

        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateEmailException();
        }

        log.info("Registered new client id={}", user.getId());
        return tokenFor(user);
    }

    AuthResponse tokenFor(User user) {
        return new AuthResponse(jwtService.issue(user), "Bearer", jwtProperties.expiration().toSeconds(),
                UserResponse.from(user));
    }
}
