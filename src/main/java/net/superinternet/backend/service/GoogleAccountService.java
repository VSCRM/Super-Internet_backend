package net.superinternet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.repository.UserRepository;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Map;

@Log4j2
@Service
@RequiredArgsConstructor
public class GoogleAccountService {
    private final UserRepository users;

    @Transactional
    public User findOrCreate(OAuth2User principal) {
        Map<String, Object> attributes = principal.getAttributes();
        Object sub = attributes.get("sub");
        if (sub == null || String.valueOf(sub).isBlank())
            throw new IllegalStateException("Google profile has no subject id");
        String googleId = String.valueOf(sub);

        User linked = users.findByGoogleId(googleId).orElse(null);
        if (linked != null) {
            log.info("Google login for existing user id={}", linked.getId());
            return linked;
        }

        boolean verified = Boolean.TRUE.equals(attributes.get("email_verified"));
        if (!verified || !(attributes.get("email") instanceof String rawEmail) || rawEmail.isBlank())
            throw new IllegalStateException("Google account has no verified email");
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);

        User existing = users.findByEmailIgnoreCase(email).orElse(null);
        if (existing != null) {
            existing.setGoogleId(googleId);
            users.save(existing);
            log.info("Linked Google account to existing user id={}", existing.getId());
            return existing;
        }

        User user = new User();
        user.setEmail(email);
        user.setGoogleId(googleId);
        user.setRole(Role.CLIENT);
        user.setName(attributes.get("name") instanceof String n && !n.isBlank() ? n : email);
        user.setPasswordHash(null); // Google-only account
        users.saveAndFlush(user);
        log.info("Created new client id={} from Google", user.getId());
        return user;
    }
}
