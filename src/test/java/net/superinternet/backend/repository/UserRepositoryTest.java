package net.superinternet.backend.repository;

import jakarta.transaction.Transactional;
import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
public class UserRepositoryTest {
    @Autowired
    private UserRepository users;

    private User newUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setRole(Role.CLIENT);
        user.setPasswordHash("$2a$10$hash");
        return user;
    }

    @Test
    void savesUserWithDefaults() {
        User saved = users.saveAndFlush(newUser("client@gmail.com"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(saved.getUnreadMessages()).isZero();
        assertThat(saved.isConnectionApproved()).isFalse();
    }

    @Test
    void findsByEmailIgnoringCase() {
        users.saveAndFlush(newUser("Client@Gmail.com"));

        assertThat(users.findByEmailIgnoreCase("client@gmail.com")).isPresent();
        assertThat(users.existsByEmailIgnoreCase("CLIENT@GMAIL.COM")).isTrue();
    }

    @Test
    void rejectsDuplicateEmailRegardlessOfCase() {
        users.saveAndFlush(newUser("dup@gmail.com"));

        assertThatThrownBy(() -> users.saveAndFlush(newUser("DUP@gmail.com"))).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findsByGoogleId() {
        User user = newUser("google@gmail.com");
        user.setGoogleId("1234567890");
        users.saveAndFlush(user);

        assertThat(users.findByGoogleId("1234567890")).isPresent();
        assertThat(users.findByGoogleId("missing")).isEmpty();
    }

    @Test
    void storesBalanceWithTwoDecimals() {
        User user = newUser("money@gmail.com");
        user.setBalance(new BigDecimal("300.50"));

        User saved = users.saveAndFlush(user);

        assertThat(users.findById(saved.getId()).orElseThrow().getBalance()).isEqualByComparingTo("300.50");
    }
}
