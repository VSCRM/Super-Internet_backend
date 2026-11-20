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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class ProfileTest {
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

    @Test
    void meShowsBalanceAndUnreadMessages() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        User support = save(Role.SUPPORT, "s1@gmail.com");

        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(client))).andExpect(status().isOk()).andExpect(jsonPath("$.balance").value(0)).andExpect(jsonPath("$.unreadMessages").value(0)).andExpect(jsonPath("$.recurring").value(false)).andExpect(jsonPath("$.lastPaymentDate").doesNotExist());

        mockMvc.perform(post("/api/payments").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"amount\":100}")).andExpect(status().isCreated());
        mockMvc.perform(post("/api/chat/clients/" + client.getId() + "/messages").header("Authorization",
                bearer(support)).contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"hello\"}")).andExpect(status().isCreated());

        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(client))).andExpect(status().isOk()).andExpect(jsonPath("$.balance").value(100)).andExpect(jsonPath("$.unreadMessages").value(1)).andExpect(jsonPath("$.lastPaymentDate").exists());
    }

    @Test
    void staffListShowsBalanceButNeverPasswordHash() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(get("/api/users").param("role", "CLIENT").header("Authorization", bearer(support))).andExpect(status().isOk()).andExpect(jsonPath("$[0].balance").value(0)).andExpect(content().string(not(containsString("passwordHash")))).andExpect(content().string(not(containsString("password"))));
    }
}
