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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class ProfileUpdateTest {
    private static final String PROFILE_JSON = """
            {"fio":"Петренко Петро Петрович","phone":"+380671234567"}""";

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
    void clientChangesOwnNameAndPhone() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(patch("/api/users/me").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(PROFILE_JSON)).andExpect(status().isOk()).andExpect(jsonPath("$.fio").value("Петренко Петро Петрович")).andExpect(jsonPath("$.phone").value("+380671234567"));

        User reloaded = users.findById(client.getId()).orElseThrow();
        assertThat(reloaded.getFio()).isEqualTo("Петренко Петро Петрович");
        assertThat(reloaded.getPhone()).isEqualTo("+380671234567");
    }

    @Test
    void staffCanEditOwnProfileToo() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");

        mockMvc.perform(patch("/api/users/me").header("Authorization", bearer(support)).contentType(MediaType.APPLICATION_JSON).content(PROFILE_JSON)).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("SUPPORT"));
    }

    @Test
    void emailRoleAndBalanceCannotBeChanged() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        String sneaky = PROFILE_JSON.replace("}", ",\"email\":\"evil@gmail.com\",\"role\":\"ADMIN\",\"balance\":999}");

        mockMvc.perform(patch("/api/users/me").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(sneaky)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value("c1@gmail.com")).andExpect(jsonPath("$.role").value("CLIENT")).andExpect(jsonPath("$.balance").value(0));
    }

    @Test
    void invalidFieldsAreReported() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(patch("/api/users/me").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"fio\":\"Іван\",\"phone\":\"1\"}")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.fio").exists()).andExpect(jsonPath("$.fieldErrors.phone").exists());
    }

    @Test
    void anonymousCannotEditProfile() throws Exception {
        mockMvc.perform(patch("/api/users/me").contentType(MediaType.APPLICATION_JSON).content(PROFILE_JSON)).andExpect(status().isUnauthorized());
    }
}
