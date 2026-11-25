package net.superinternet.backend.web;

import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.repository.ChatMessageRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class TicketClosingTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private ChatMessageRepository messages;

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
        mockMvc.perform(post("/api/chat/messages").header("Authorization", bearer(client))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"" + text + "\"}"))
                .andExpect(status().isCreated());
    }

    private void staffSays(User staff, User client, String text) throws Exception {
        mockMvc.perform(post("/api/chat/clients/" + client.getId() + "/messages")
                        .header("Authorization", bearer(staff))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"" + text + "\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void supportClosesTheTicketAndTheWholeThreadIsDeleted() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        User support = save(Role.SUPPORT, "s1@gmail.com");
        clientSays(client, "help");
        staffSays(support, client, "hello");
        staffSays(support, client, "are you there");

        mockMvc.perform(delete("/api/chat/clients/" + client.getId() + "/messages")
                        .header("Authorization", bearer(support)))
                .andExpect(status().isNoContent());

        assertThat(messages.findByClientIdOrderBySentAtAsc(client.getId())).isEmpty();
        mockMvc.perform(get("/api/chat/messages").header("Authorization", bearer(client)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/chat/conversations").header("Authorization", bearer(support)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void closingResetsTheUnreadCounterOfTheClient() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        User support = save(Role.SUPPORT, "s1@gmail.com");
        staffSays(support, client, "hello");
        staffSays(support, client, "are you there");
        assertThat(users.findById(client.getId()).orElseThrow().getUnreadMessages()).isEqualTo(2);

        mockMvc.perform(delete("/api/chat/clients/" + client.getId() + "/messages")
                        .header("Authorization", bearer(support)))
                .andExpect(status().isNoContent());

        assertThat(users.findById(client.getId()).orElseThrow().getUnreadMessages()).isZero();
    }

    @Test
    void closingOneTicketLeavesOtherThreadsAlone() throws Exception {
        User first = save(Role.CLIENT, "c1@gmail.com");
        User second = save(Role.CLIENT, "c2@gmail.com");
        User admin = save(Role.ADMIN, "a1@gmail.com");
        clientSays(first, "one");
        clientSays(second, "two");

        mockMvc.perform(delete("/api/chat/clients/" + first.getId() + "/messages")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isNoContent());

        assertThat(messages.findByClientIdOrderBySentAtAsc(first.getId())).isEmpty();
        assertThat(messages.findByClientIdOrderBySentAtAsc(second.getId())).hasSize(1);
    }

    @Test
    void clientCanWriteAgainAfterTheTicketWasClosed() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        User support = save(Role.SUPPORT, "s1@gmail.com");
        clientSays(client, "first problem");
        mockMvc.perform(delete("/api/chat/clients/" + client.getId() + "/messages")
                        .header("Authorization", bearer(support)))
                .andExpect(status().isNoContent());

        clientSays(client, "second problem");

        mockMvc.perform(get("/api/chat/clients/" + client.getId() + "/messages")
                        .header("Authorization", bearer(support)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].body").value("second problem"));
    }

    @Test
    void closingAnEmptyThreadIsNotAnError() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        User support = save(Role.SUPPORT, "s1@gmail.com");

        mockMvc.perform(delete("/api/chat/clients/" + client.getId() + "/messages")
                        .header("Authorization", bearer(support)))
                .andExpect(status().isNoContent());
    }

    @Test
    void unknownClientAndNonClientAccountsAreNotFound() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User admin = save(Role.ADMIN, "a1@gmail.com");

        mockMvc.perform(delete("/api/chat/clients/999999/messages").header("Authorization", bearer(support)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/chat/clients/" + admin.getId() + "/messages")
                        .header("Authorization", bearer(support)))
                .andExpect(status().isNotFound());
    }

    @Test
    void clientsAndAnonymousCannotCloseTickets() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        User other = save(Role.CLIENT, "c2@gmail.com");
        clientSays(other, "mine");

        mockMvc.perform(delete("/api/chat/clients/" + client.getId() + "/messages")
                        .header("Authorization", bearer(client)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/chat/clients/" + other.getId() + "/messages")
                        .header("Authorization", bearer(client)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/chat/clients/" + other.getId() + "/messages"))
                .andExpect(status().isUnauthorized());

        assertThat(messages.findByClientIdOrderBySentAtAsc(other.getId())).hasSize(1);
    }
}
