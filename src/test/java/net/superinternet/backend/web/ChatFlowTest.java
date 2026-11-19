package net.superinternet.backend.web;

import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.SenderRole;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class ChatFlowTest {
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
        mockMvc.perform(post("/api/chat/messages").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"" + text + "\"}")).andExpect(status().isCreated());
    }

    private void staffSays(User staff, User client, String text) throws Exception {
        mockMvc.perform(post("/api/chat/clients/" + client.getId() + "/messages").header("Authorization",
                bearer(staff)).contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"" + text + "\"}")).andExpect(status().isCreated());
    }

    @Test
    void clientWritesAndReadsOwnThreadInOrder() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        clientSays(client, "first");
        clientSays(client, "second");

        mockMvc.perform(get("/api/chat/messages").header("Authorization", bearer(client))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2)).andExpect(jsonPath("$[0].body").value("first")).andExpect(jsonPath("$[1].body").value("second")).andExpect(jsonPath("$[0].senderRole").value("CLIENT")).andExpect(jsonPath("$[0].clientId").value(client.getId().intValue()));
    }

    @Test
    void clientCannotChooseThreadOrSenderRole() throws Exception {
        User victim = save(Role.CLIENT, "victim@gmail.com");
        User attacker = save(Role.CLIENT, "attacker@gmail.com");
        String sneaky = "{\"body\":\"hi\",\"senderRole\":\"SUPPORT\",\"clientId\":" + victim.getId() + "}";

        mockMvc.perform(post("/api/chat/messages").header("Authorization", bearer(attacker)).contentType(MediaType.APPLICATION_JSON).content(sneaky)).andExpect(status().isCreated()).andExpect(jsonPath("$.senderRole").value("CLIENT")).andExpect(jsonPath("$.clientId").value(attacker.getId().intValue()));

        mockMvc.perform(get("/api/chat/messages").header("Authorization", bearer(victim))).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void supportReplyRaisesUnreadAndClientReadingResetsIt() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        User support = save(Role.SUPPORT, "s1@gmail.com");
        staffSays(support, client, "hello");
        staffSays(support, client, "are you there");

        assertThat(users.findById(client.getId()).orElseThrow().getUnreadMessages()).isEqualTo(2);

        mockMvc.perform(get("/api/chat/messages").header("Authorization", bearer(client))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2)).andExpect(jsonPath("$[0].senderRole").value("SUPPORT")).andExpect(jsonPath("$[0].senderId").value(support.getId().intValue())).andExpect(jsonPath("$[0].read").value(true));

        assertThat(users.findById(client.getId()).orElseThrow().getUnreadMessages()).isZero();
    }

    @Test
    void staffReadingMarksClientMessagesRead() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        User support = save(Role.SUPPORT, "s1@gmail.com");
        clientSays(client, "help");
        assertThat(messages.countByClientIdAndSenderRoleAndReadFalse(client.getId(), SenderRole.CLIENT)).isEqualTo(1);

        mockMvc.perform(get("/api/chat/clients/" + client.getId() + "/messages").header("Authorization",
                bearer(support))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].read").value(true));

        assertThat(messages.countByClientIdAndSenderRoleAndReadFalse(client.getId(), SenderRole.CLIENT)).isZero();
    }

    @Test
    void adminCanReplyAndIsStoredAsSupportSide() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        User admin = save(Role.ADMIN, "a1@gmail.com");

        mockMvc.perform(post("/api/chat/clients/" + client.getId() + "/messages").header("Authorization",
                bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"from admin\"}")).andExpect(status().isCreated()).andExpect(jsonPath("$.senderRole").value("SUPPORT")).andExpect(jsonPath("$.senderId").value(admin.getId().intValue()));
    }

    @Test
    void threadsAreIsolatedBetweenClients() throws Exception {
        User first = save(Role.CLIENT, "c1@gmail.com");
        User second = save(Role.CLIENT, "c2@gmail.com");
        clientSays(first, "private");

        mockMvc.perform(get("/api/chat/messages").header("Authorization", bearer(second))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void clientCannotUseStaffEndpoints() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        User other = save(Role.CLIENT, "c2@gmail.com");

        mockMvc.perform(get("/api/chat/clients/" + other.getId() + "/messages").header("Authorization",
                bearer(client))).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/chat/clients/" + other.getId() + "/messages").header("Authorization",
                bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"x\"}")).andExpect(status().isForbidden());
    }

    @Test
    void staffCannotUseClientEndpoints() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");

        mockMvc.perform(get("/api/chat/messages").header("Authorization", bearer(support))).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/chat/messages").header("Authorization", bearer(support)).contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"x\"}")).andExpect(status().isForbidden());
    }

    @Test
    void anonymousIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/chat/messages")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/chat/messages").contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"x\"}")).andExpect(status().isUnauthorized());
    }

    @Test
    void staffCannotWriteToUnknownUserOrNonClient() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User otherStaff = save(Role.SUPPORT, "s2@gmail.com");

        mockMvc.perform(post("/api/chat/clients/999999/messages").header("Authorization", bearer(support)).contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"x\"}")).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/chat/clients/" + otherStaff.getId() + "/messages").header("Authorization",
                bearer(support)).contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"x\"}")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/chat/clients/" + otherStaff.getId() + "/messages").header("Authorization",
                bearer(support))).andExpect(status().isNotFound());
    }

    @Test
    void invalidBodiesAreRejected() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        for (String json : new String[]{"{}", "{\"body\":\"\"}", "{\"body\":\"   \"}",
                "{\"body\":\"" + "a".repeat(2001) + "\"}"}) {
            mockMvc.perform(post("/api/chat/messages").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.body").exists());
        }
    }
}
