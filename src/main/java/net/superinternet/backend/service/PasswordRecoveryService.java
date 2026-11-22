package net.superinternet.backend.service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.dto.AuthResponse;
import net.superinternet.backend.dto.ResetPasswordRequest;
import net.superinternet.backend.entity.PasswordResetCode;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.error.InvalidRecoveryCodeException;
import net.superinternet.backend.repository.PasswordResetCodeRepository;
import net.superinternet.backend.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Log4j2
@Service
@RequiredArgsConstructor
public class PasswordRecoveryService {
    private static final Duration COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();
    private final UserRepository users;
    private final PasswordResetCodeRepository codes;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetMailer mailer;
    private final AuthService authService;

    // Compared against when there is nothing to check, so response time does not reveal which emails exist
    private String dummyHash;

    @PostConstruct
    void initDummyHash() {
        dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    // Always completes the same way, whether or not the email belongs to an account
    @Transactional
    public void request(String email) {
        User found = users.findByEmailIgnoreCase(email.trim()).orElse(null);
        // Row lock: two parallel requests cannot create two codes for one user
        User user = found == null ? null : users.findByIdForUpdate(found.getId()).orElse(null);
        if (user == null) {
            passwordEncoder.matches("000000", dummyHash);
            log.info("Password recovery requested for an unknown email");
            return;
        }

        Instant now = Instant.now();
        PasswordResetCode code = codes.findByUserId(user.getId()).orElse(null);
        if (code != null && code.getCreatedAt().plus(COOLDOWN).isAfter(now)) {
            log.info("Password recovery for user id={} skipped: cooldown", user.getId());
            return;
        }

        String plain = String.format("%06d", RANDOM.nextInt(1_000_000));
        if (code == null) {
            code = new PasswordResetCode();
            code.setUser(user);
        }
        code.setCodeHash(passwordEncoder.encode(plain));
        code.setExpiresAt(now.plus(PasswordResetMailer.CODE_TTL));
        code.setFailedAttempts(0);
        code.setCreatedAt(now);
        codes.save(code);

        mailer.sendCode(user.getEmail(), plain);
        log.info("Password recovery code issued for user id={}", user.getId());
    }

    // noRollbackFor: the failed-attempt counter must be saved even though the request ends with an error
    @Transactional(noRollbackFor = InvalidRecoveryCodeException.class)
    public void verify(String email, String plainCode) {
        checkCode(email, plainCode);
    }

    @Transactional(noRollbackFor = InvalidRecoveryCodeException.class)
    public AuthResponse reset(ResetPasswordRequest request) {
        PasswordResetCode code = checkCode(request.email(), request.code());
        User user = code.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        codes.delete(code);

        log.info("Password reset for user id={}", user.getId());
        return authService.tokenFor(user);
    }

    private PasswordResetCode checkCode(String email, String plainCode) {
        User found = users.findByEmailIgnoreCase(email.trim()).orElse(null);
        // Row lock: parallel guesses cannot dodge the attempt counter
        User user = found == null ? null : users.findByIdForUpdate(found.getId()).orElse(null);
        PasswordResetCode code = user == null ? null : codes.findByUserId(user.getId()).orElse(null);

        // The hash comparison always runs, so timing does not tell "no code" from "wrong code"
        boolean matches = passwordEncoder.matches(plainCode, code == null ? dummyHash : code.getCodeHash());
        boolean usable =
                code != null && code.getFailedAttempts() < MAX_FAILED_ATTEMPTS && code.getExpiresAt().isAfter(Instant.now());

        if (!usable || !matches) {
            if (usable)
                code.setFailedAttempts(code.getFailedAttempts() + 1);
            log.warn("Invalid password recovery code attempt");
            throw new InvalidRecoveryCodeException();
        }
        return code;
    }
}
