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
class PaymentFlowTest {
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

    private void topUp(User client, String json) throws Exception {
        mockMvc.perform(post("/api/payments").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isCreated());
    }

    @Test
    void topUpIncreasesBalanceAndReturnsReceipt() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(post("/api/payments").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"amount\":100.50}")).andExpect(status().isCreated()).andExpect(jsonPath("$.amount").value(100.5)).andExpect(jsonPath("$.balanceAfter").value(100.5)).andExpect(jsonPath("$.currency").value("UAH")).andExpect(jsonPath("$.gateway").value("MOCK")).andExpect(jsonPath("$.userId").value(client.getId().intValue())).andExpect(jsonPath("$.transactionId").value(org.hamcrest.Matchers.startsWith("MOCK-")));

        topUp(client, "{\"amount\":50,\"recurring\":true}");

        mockMvc.perform(get("/api/payments/balance").header("Authorization", bearer(client))).andExpect(status().isOk()).andExpect(jsonPath("$.balance").value(150.5)).andExpect(jsonPath("$.recurring").value(true)).andExpect(jsonPath("$.lastPaymentDate").exists());
    }

    @Test
    void clientCannotSendUserIdOrCurrency() throws Exception {
        User victim = save(Role.CLIENT, "victim@gmail.com");
        User attacker = save(Role.CLIENT, "attacker@gmail.com");
        String sneaky = "{\"amount\":10,\"userId\":" + victim.getId() + ",\"currency\":\"USD\"}";

        topUp(attacker, sneaky);

        mockMvc.perform(get("/api/payments/balance").header("Authorization", bearer(victim))).andExpect(jsonPath("$.balance").value(0));
        mockMvc.perform(get("/api/payments/balance").header("Authorization", bearer(attacker))).andExpect(jsonPath("$.balance").value(10));
    }

    @Test
    void invalidAmountsAreRejected() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        for (String body : new String[]{"{}", "{\"amount\":0}", "{\"amount\":-5}", "{\"amount\":0.001}", "{\"amount\":1.234}", "{\"amount\":1000000.01}", "{\"amount\":\"abc\"}"}) {
            mockMvc.perform(post("/api/payments").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        mockMvc.perform(get("/api/payments/balance").header("Authorization", bearer(client))).andExpect(jsonPath("$.balance").value(0));
    }

    @Test
    void emptyAmountReportsFieldError() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(post("/api/payments").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.amount").exists());
    }

    @Test
    void historyIsNewestFirstAndOwnOnly() throws Exception {
        User first = save(Role.CLIENT, "c1@gmail.com");
        User second = save(Role.CLIENT, "c2@gmail.com");
        topUp(first, "{\"amount\":10}");
        topUp(first, "{\"amount\":20}");
        topUp(second, "{\"amount\":99}");

        mockMvc.perform(get("/api/payments/me").header("Authorization", bearer(first))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2)).andExpect(jsonPath("$[0].amount").value(20)).andExpect(jsonPath("$[1].amount").value(10));
    }

    @Test
    void staffAndAnonymousCannotTopUp() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User admin = save(Role.ADMIN, "a1@gmail.com");
        String body = "{\"amount\":10}";

        mockMvc.perform(post("/api/payments").header("Authorization", bearer(support)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/payments").header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/payments").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/payments/balance")).andExpect(status().isUnauthorized());
    }

    @Test
    void staffReadsClientHistoryButClientCannot() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = save(Role.CLIENT, "c1@gmail.com");
        topUp(client, "{\"amount\":30}");

        mockMvc.perform(get("/api/payments").param("userId", client.getId().toString()).header("Authorization",
                bearer(support))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].amount").value(30));
        mockMvc.perform(get("/api/payments").param("userId", client.getId().toString()).header("Authorization",
                bearer(client))).andExpect(status().isForbidden());
    }

    @Test
    void historyOfUnknownUserIsNotFound() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");

        mockMvc.perform(get("/api/payments").param("userId", "999999").header("Authorization", bearer(support))).andExpect(status().isNotFound());
    }

    @Test
    void staffCannotUseClientOnlyEndpoints() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");

        mockMvc.perform(get("/api/payments/me").header("Authorization", bearer(support))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/payments/balance").header("Authorization", bearer(support))).andExpect(status().isForbidden());
    }
}
