package net.superinternet.backend.config;

import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

// Creates the first ADMIN from BOOTSTRAP_ADMIN_EMAIL / BOOTSTRAP_ADMIN_PASSWORD when both are set
@Log4j2
@Component
public class AdminBootstrap implements ApplicationRunner {
    private static final int MIN_PASSWORD_LENGTH = 10;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminBootstrap(UserRepository users, PasswordEncoder passwordEncoder, @Value("${app.bootstrap.admin" +
                                                                                                ".email:}") String email, @Value("${app.bootstrap.admin.password:}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank())
            return;
        if (password.length() < MIN_PASSWORD_LENGTH)
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD must be at least " + MIN_PASSWORD_LENGTH + " " + "characters");

        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(normalized)) {
            log.info("Bootstrap admin already exists, nothing to do");
            return;
        }

        User admin = new User();
        admin.setEmail(normalized);
        admin.setRole(Role.ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(password));
        users.save(admin);
        log.info("Bootstrap admin created id={}", admin.getId());
    }
}
