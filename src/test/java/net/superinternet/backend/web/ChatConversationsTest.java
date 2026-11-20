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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class ChatConversationsTest {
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

    private void clientSays(User client, String text) throws Exception {
        mockMvc.perform(post("/api/chat/messages").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"" + text + "\"}")).andExpect(status().isCreated());
    }

    private void staffSays(User staff, User client, String text) throws Exception {
        mockMvc.perform(post("/api/chat/clients/" + client.getId() + "/messages").header("Authorization",
                bearer(staff)).contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"" + text + "\"}")).andExpect(status().isCreated());
    }

    @Test
    void listShowsLastMessageAndUnreadPerClientNewestFirst() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User first = save(Role.CLIENT, "c1@gmail.com");
        User second = save(Role.CLIENT, "c2@gmail.com");
        clientSays(first, "a");
        staffSays(support, first, "b");
        clientSays(second, "x");
        clientSays(second, "y");

        mockMvc.perform(get("/api/chat/conversations").header("Authorization", bearer(support))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2)).andExpect(jsonPath("$[0].clientId").value(second.getId().intValue())).andExpect(jsonPath("$[0].clientEmail").value("c2@gmail.com")).andExpect(jsonPath("$[0].lastMessage").value("y")).andExpect(jsonPath("$[0].lastSenderRole").value("CLIENT")).andExpect(jsonPath("$[0].unreadFromClient").value(2)).andExpect(jsonPath("$[1].clientId").value(first.getId().intValue())).andExpect(jsonPath("$[1].lastMessage").value("b")).andExpect(jsonPath("$[1].lastSenderRole").value("SUPPORT")).andExpect(jsonPath("$[1].unreadFromClient").value(1));
    }

    @Test
    void openingAThreadClearsItsUnreadCountInTheList() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = save(Role.CLIENT, "c1@gmail.com");
        clientSays(client, "help");

        mockMvc.perform(get("/api/chat/clients/" + client.getId() + "/messages").header("Authorization",
                bearer(support))).andExpect(status().isOk());

        mockMvc.perform(get("/api/chat/conversations").header("Authorization", bearer(support))).andExpect(jsonPath(
                "$[0].unreadFromClient").value(0));
    }

    @Test
    void emptyWhenNobodyWroteYet() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(get("/api/chat/conversations").header("Authorization", bearer(support))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void onlyStaffMaySeeConversations() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(get("/api/chat/conversations").header("Authorization", bearer(client))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/chat/conversations")).andExpect(status().isUnauthorized());
    }
}
