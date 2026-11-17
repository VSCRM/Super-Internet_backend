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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class RoleAccessTest {
    private static final String STAFF_JSON = """
            {"email":"staff1@gmail.com","phone":"+380501234567",
             "fio":"Петренко Петро Петрович","password":"Secret1"}""";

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
    void listUsersRequiresToken() throws Exception {
        mockMvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
    }

    @Test
    void clientCannotListUsers() throws Exception {
        User client = save(Role.CLIENT, "client@gmail.com");

        mockMvc.perform(get("/api/users").header("Authorization", bearer(client))).andExpect(status().isForbidden()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    @Test
    void supportCanListAndFilterUsers() throws Exception {
        User support = save(Role.SUPPORT, "support@gmail.com");
        save(Role.CLIENT, "client@gmail.com");

        mockMvc.perform(get("/api/users").header("Authorization", bearer(support))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/users").param("role", "CLIENT").header("Authorization", bearer(support))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].role").value("CLIENT"));
    }

    @Test
    void getUserNeverExposesPasswordHash() throws Exception {
        User admin = save(Role.ADMIN, "admin@gmail.com");

        mockMvc.perform(get("/api/users/" + admin.getId()).header("Authorization", bearer(admin))).andExpect(status().isOk()).andExpect(jsonPath("$.email").value("admin@gmail.com")).andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void unknownUserIsNotFound() throws Exception {
        User admin = save(Role.ADMIN, "admin@gmail.com");

        mockMvc.perform(get("/api/users/999999").header("Authorization", bearer(admin))).andExpect(status().isNotFound());
    }

    @Test
    void supportCannotCreateStaff() throws Exception {
        User support = save(Role.SUPPORT, "support@gmail.com");

        mockMvc.perform(post("/api/admin/staff").header("Authorization", bearer(support)).contentType(MediaType.APPLICATION_JSON).content(STAFF_JSON)).andExpect(status().isForbidden());
    }

    @Test
    void adminCreatesSupportAccountThatCanLogIn() throws Exception {
        User admin = save(Role.ADMIN, "admin@gmail.com");

        mockMvc.perform(post("/api/admin/staff").header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON).content(STAFF_JSON)).andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("SUPPORT")).andExpect(jsonPath("$.passwordHash").doesNotExist());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"staff1@gmail.com","password":"Secret1"}""")).andExpect(status().isOk()).andExpect(jsonPath(
                        "$.user.role").value("SUPPORT"));
    }

    @Test
    void adminCannotCreateStaffWithTakenEmail() throws Exception {
        User admin = save(Role.ADMIN, "admin@gmail.com");
        save(Role.CLIENT, "staff1@gmail.com");

        mockMvc.perform(post("/api/admin/staff").header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON).content(STAFF_JSON)).andExpect(status().isConflict());
    }
}
