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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class PasswordSetupTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User save(String email, String password) {
        User user = new User();
        user.setEmail(email);
        user.setRole(Role.CLIENT);
        user.setPasswordHash(password == null ? null: passwordEncoder.encode(password));
        return users.saveAndFlush(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.issue(user);
    }

    private static String body(String current, String next) {
        return current == null ? "{\"newPassword\":\"" + next + "\"}":
                "{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}";
    }

    private void login(String email, String password, int expected) throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}")).andExpect(status().is(expected));
    }

    @Test
    void profileTellsWhetherTheAccountHasAPassword() throws Exception {
        User google = save("g1@gmail.com", null);
        User regular = save("c1@gmail.com", "Secret1");

        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(google))).andExpect(jsonPath("$.hasPassword").value(false));
        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(regular))).andExpect(jsonPath("$.hasPassword").value(true));
    }

    @Test
    void googleAccountCreatesPasswordAndThenLogsInWithIt() throws Exception {
        User google = save("g1@gmail.com", null);
        login("g1@gmail.com", "Newpass1", 401);

        mockMvc.perform(put("/api/users/me/password").header("Authorization", bearer(google)).contentType(MediaType.APPLICATION_JSON).content(body(null, "Newpass1"))).andExpect(status().isNoContent());

        login("g1@gmail.com", "Newpass1", 200);
        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(google))).andExpect(jsonPath("$.hasPassword").value(true));
    }

    @Test
    void changingAnExistingPasswordNeedsTheCurrentOne() throws Exception {
        User client = save("c1@gmail.com", "Secret1");

        mockMvc.perform(put("/api/users/me/password").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(body(null, "Newpass1"))).andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/users/me/password").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(body("Wrong111", "Newpass1"))).andExpect(status().isBadRequest());
        login("c1@gmail.com", "Secret1", 200);

        mockMvc.perform(put("/api/users/me/password").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(body("Secret1", "Newpass1"))).andExpect(status().isNoContent());
        login("c1@gmail.com", "Newpass1", 200);
        login("c1@gmail.com", "Secret1", 401);
    }

    @Test
    void weakPasswordAndMissingTokenAreRejected() throws Exception {
        User google = save("g1@gmail.com", null);

        mockMvc.perform(put("/api/users/me/password").header("Authorization", bearer(google)).contentType(MediaType.APPLICATION_JSON).content(body(null, "abc"))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.newPassword").exists());
        mockMvc.perform(put("/api/users/me/password").contentType(MediaType.APPLICATION_JSON).content(body(null, "Newpass1"))).andExpect(status().isUnauthorized());
    }
}
