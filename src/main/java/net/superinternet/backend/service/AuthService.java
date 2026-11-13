package net.superinternet.backend.service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.config.JwtProperties;
import net.superinternet.backend.dto.AuthResponse;
import net.superinternet.backend.dto.LoginRequest;
import net.superinternet.backend.dto.RegisterRequest;
import net.superinternet.backend.dto.UserResponse;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.error.DuplicateEmailException;
import net.superinternet.backend.error.InvalidCredentialsException;
import net.superinternet.backend.repository.UserRepository;
import net.superinternet.backend.security.JwtService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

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

    // Hash compared against when the email is unknown, so response time does not reveal which emails exist
    private String dummyHash;

    @PostConstruct
    void initDummyHash() {
        dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = users.findByEmailIgnoreCase(request.email().trim()).orElse(null);
        String hash = (user != null && user.getPasswordHash() != null) ? user.getPasswordHash() : dummyHash;

        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (user == null || user.getPasswordHash() == null || !matches) {
            log.warn("Failed login attempt");
            throw new InvalidCredentialsException();
        }

        log.info("User id={} logged in", user.getId());
        return tokenFor(user);
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(Long userId) {
        return users.findById(userId).map(UserResponse::from).orElseThrow(() -> new BadCredentialsException("User no longer exists"));
    }
}
