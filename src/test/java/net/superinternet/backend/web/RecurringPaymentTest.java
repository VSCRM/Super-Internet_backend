package net.superinternet.backend.web;

import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.repository.UserRepository;
import net.superinternet.backend.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class RecurringPaymentTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private JwtService jwtService;

    private User save(Role role, String email) {
        User user = new User();
        user.setEmail(email);
        user.setRole(role);
        user.setPasswordHash("$2a$10$unused");
        return users.saveAndFlush(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.issue(user);
    }

    private void setRecurring(User client, boolean value) throws Exception {
        mockMvc.perform(patch("/api/payments/recurring").header("Authorization", bearer(client))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"recurring\":" + value + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recurring").value(value));
    }

    @Test
    void clientTurnsRecurringPaymentOnAndOff() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        setRecurring(client, true);
        assertThat(users.findById(client.getId()).orElseThrow().isRecurring()).isTrue();
        mockMvc.perform(get("/api/payments/balance").header("Authorization", bearer(client)))
                .andExpect(jsonPath("$.recurring").value(true));

        setRecurring(client, false);
        assertThat(users.findById(client.getId()).orElseThrow().isRecurring()).isFalse();
    }

    @Test
    void togglingDoesNotTouchTheBalance() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        client.setBalance(new BigDecimal("125.50"));
        users.saveAndFlush(client);

        mockMvc.perform(patch("/api/payments/recurring").header("Authorization", bearer(client))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"recurring\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(125.5))
                .andExpect(jsonPath("$.currency").value("UAH"));
    }

    @Test
    void togglingOneClientDoesNotAffectAnother() throws Exception {
        User first = save(Role.CLIENT, "c1@gmail.com");
        User second = save(Role.CLIENT, "c2@gmail.com");

        setRecurring(first, true);

        assertThat(users.findById(second.getId()).orElseThrow().isRecurring()).isFalse();
    }

    @Test
    void missingFlagIsRejected() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        setRecurring(client, true);

        mockMvc.perform(patch("/api/payments/recurring").header("Authorization", bearer(client))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.recurring").exists());

        assertThat(users.findById(client.getId()).orElseThrow().isRecurring()).isTrue();
    }

    @Test
    void staffAndAnonymousCannotToggle() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");

        mockMvc.perform(patch("/api/payments/recurring").header("Authorization", bearer(support))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"recurring\":true}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/payments/recurring").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recurring\":true}"))
                .andExpect(status().isUnauthorized());
    }
}
