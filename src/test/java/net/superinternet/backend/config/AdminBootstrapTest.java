package net.superinternet.backend.config;

import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class AdminBootstrapTest {
    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder encoder;

    private AdminBootstrap bootstrap(String email, String password) {
        return new AdminBootstrap(users, encoder, email, password);
    }

    @Test
    void createsAdminWithHashedPassword() {
        bootstrap("Boss@Gmail.com", "LongPassword1").run(null);

        var admin = users.findByEmailIgnoreCase("boss@gmail.com").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.getPasswordHash()).startsWith("$2").doesNotContain("LongPassword1");
    }

    @Test
    void runningTwiceDoesNotCreateDuplicates() {
        bootstrap("boss@gmail.com", "LongPassword1").run(null);
        bootstrap("boss@gmail.com", "LongPassword1").run(null);

        assertThat(users.findAllByRole(Role.ADMIN)).hasSize(1);
    }

    @Test
    void doesNothingWhenNotConfigured() {
        bootstrap("", "").run(null);

        assertThat(users.count()).isZero();
    }

    @Test
    void refusesShortPassword() {
        assertThatThrownBy(() -> bootstrap("boss@gmail.com", "short").run(null)).isInstanceOf(IllegalStateException.class);
    }
}
