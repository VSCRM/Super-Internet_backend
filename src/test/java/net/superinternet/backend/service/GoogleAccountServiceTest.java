package net.superinternet.backend.service;

import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class GoogleAccountServiceTest {
    @Autowired
    private GoogleAccountService service;

    @Autowired
    private UserRepository users;

    private OAuth2User google(String sub, String email, boolean verified) {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("sub", sub);
        attributes.put("email", email);
        attributes.put("email_verified", verified);
        attributes.put("name", "Іван Іваненко");
        return new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")), attributes, "sub");
    }

    @Test
    void createsClientWithoutPasswordForNewGoogleUser() {
        User user = service.findOrCreate(google("1001", "New.User@Gmail.com", true));

        assertThat(user.getId()).isNotNull();
        assertThat(user.getEmail()).isEqualTo("new.user@gmail.com");
        assertThat(user.getGoogleId()).isEqualTo("1001");
        assertThat(user.getRole()).isEqualTo(Role.CLIENT);
        assertThat(user.getPasswordHash()).isNull();
    }

    @Test
    void secondLoginReturnsTheSameUser() {
        User first = service.findOrCreate(google("1001", "a@gmail.com", true));
        User second = service.findOrCreate(google("1001", "changed@gmail.com", true));

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void linksExistingAccountByVerifiedEmailAndKeepsItsRole() {
        User existing = new User();
        existing.setEmail("staff@gmail.com");
        existing.setRole(Role.SUPPORT);
        existing.setPasswordHash("$2a$10$hash");
        users.saveAndFlush(existing);

        User linked = service.findOrCreate(google("2002", "STAFF@gmail.com", true));

        assertThat(linked.getId()).isEqualTo(existing.getId());
        assertThat(linked.getGoogleId()).isEqualTo("2002");
        assertThat(linked.getRole()).isEqualTo(Role.SUPPORT);
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void refusesUnverifiedEmailSoAccountsCannotBeTakenOver() {
        User existing = new User();
        existing.setEmail("victim@gmail.com");
        existing.setRole(Role.CLIENT);
        users.saveAndFlush(existing);

        assertThatThrownBy(() -> service.findOrCreate(google("3003", "victim@gmail.com", false))).isInstanceOf(IllegalStateException.class);
        assertThat(users.findByEmailIgnoreCase("victim@gmail.com").orElseThrow().getGoogleId()).isNull();
    }
}
