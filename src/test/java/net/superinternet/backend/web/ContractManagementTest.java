package net.superinternet.backend.web;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.repository.ChargeRepository;
import net.superinternet.backend.repository.ContractRepository;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class ContractManagementTest {
    private static final String CONTRACT_JSON = """
            {"fio":"Іваненко Іван Іванович","phone":"+380501234567","email":"client@gmail.com",
             "address":"Київ, вул. Хрещатик, 1","serviceType":"INTERNET_TV"}""";

    private static final String CORRECTION_JSON = """
            {"fio":"Петренко Петро Петрович","phone":"+380671234567","email":"New@Gmail.com",
             "address":"Львів, пл. Ринок, 2"}""";

    @PersistenceContext private EntityManager em;

    @Autowired private MockMvc mockMvc;

    @Autowired private UserRepository users;

    @Autowired private ContractRepository contracts;

    @Autowired private ChargeRepository charges;

    @Autowired private JwtService jwtService;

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

    private String submit(User client) throws Exception {
        String body = mockMvc.perform(post("/api/contracts").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(CONTRACT_JSON)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    @Test
    void clientChangesOnlyTheAddressOfOwnContract() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        submit(client);
        String sneaky = "{\"address\":\"Одеса, вул. Дерибасівська, 3\",\"fio\":\"Хтось Інший Іванович\"," + "\"status\":\"ACTIVE\",\"equipmentId\":\"EQ1\"}";

        mockMvc.perform(patch("/api/contracts/me").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(sneaky)).andExpect(status().isOk()).andExpect(jsonPath("$.address").value("Одеса, вул. Дерибасівська, 3")).andExpect(jsonPath("$.fio").value("Іваненко Іван Іванович")).andExpect(jsonPath("$.status").value("PENDING")).andExpect(jsonPath("$.equipmentId").value(org.hamcrest.Matchers.not("EQ1")));
    }

    @Test
    void blankAddressIsRejected() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        submit(client);

        mockMvc.perform(patch("/api/contracts/me").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"address\":\"  \"}")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.address").exists());
    }

    @Test
    void clientWithoutContractGetsNotFound() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(patch("/api/contracts/me").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"address\":\"Київ\"}")).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/contracts/me").header("Authorization", bearer(client))).andExpect(status().isNotFound());
    }

    @Test
    void staffCorrectsContactDataButNotTariffOrEquipment() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        String id = submit(save(Role.CLIENT, "c1@gmail.com"));
        String original = mockMvc.perform(get("/api/contracts").header("Authorization", bearer(support))).andReturn().getResponse().getContentAsString();
        String equipmentId = JsonPath.read(original, "$[0].equipmentId");

        mockMvc.perform(patch("/api/contracts/" + id).header("Authorization", bearer(support)).contentType(MediaType.APPLICATION_JSON).content(CORRECTION_JSON)).andExpect(status().isOk()).andExpect(jsonPath("$.fio").value("Петренко Петро Петрович")).andExpect(jsonPath("$.phone").value("+380671234567")).andExpect(jsonPath("$.email").value("new@gmail.com")).andExpect(jsonPath("$.address").value("Львів, пл. Ринок, 2")).andExpect(jsonPath("$.serviceType").value("INTERNET_TV")).andExpect(jsonPath("$.status").value("PENDING")).andExpect(jsonPath("$.equipmentId").value(equipmentId));
    }

    @Test
    void adminCanCorrectAContractToo() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com");
        String id = submit(save(Role.CLIENT, "c1@gmail.com"));

        mockMvc.perform(patch("/api/contracts/" + id).header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON).content(CORRECTION_JSON)).andExpect(status().isOk());
    }

    @Test
    void invalidCorrectionIsReported() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        String id = submit(save(Role.CLIENT, "c1@gmail.com"));

        mockMvc.perform(patch("/api/contracts/" + id).header("Authorization", bearer(support)).contentType(MediaType.APPLICATION_JSON).content("{\"fio\":\"Іван\",\"phone\":\"1\",\"email\":\"x\",\"address\":\"\"}")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.fio").exists()).andExpect(jsonPath("$.fieldErrors.phone").exists()).andExpect(jsonPath("$.fieldErrors.email").exists()).andExpect(jsonPath("$.fieldErrors.address").exists());
    }

    @Test
    void correctingAnUnknownContractIsNotFound() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");

        mockMvc.perform(patch("/api/contracts/" + UUID.randomUUID()).header("Authorization", bearer(support)).contentType(MediaType.APPLICATION_JSON).content(CORRECTION_JSON)).andExpect(status().isNotFound());
    }

    @Test
    void clientCannotUseTheStaffCorrection() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        String id = submit(client);

        mockMvc.perform(patch("/api/contracts/" + id).header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(CORRECTION_JSON)).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/contracts/" + id).contentType(MediaType.APPLICATION_JSON).content(CORRECTION_JSON)).andExpect(status().isUnauthorized());
    }

    @Test
    void clientCancelsContractAndCanSubmitANewOne() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = save(Role.CLIENT, "c1@gmail.com");
        String id = submit(client);
        mockMvc.perform(post("/api/contracts/" + id + "/approve").header("Authorization", bearer(support))).andExpect(status().isOk());
        assertThat(users.findById(client.getId()).orElseThrow().isConnectionApproved()).isTrue();

        mockMvc.perform(delete("/api/contracts/me").header("Authorization", bearer(client))).andExpect(status().isNoContent());

        assertThat(contracts.existsByUserId(client.getId())).isFalse();
        User reloaded = users.findById(client.getId()).orElseThrow();
        assertThat(reloaded.isConnectionApproved()).isFalse();
        assertThat(reloaded.getEquipmentStatus()).isNull();
        mockMvc.perform(get("/api/contracts/me").header("Authorization", bearer(client))).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/contracts").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(CONTRACT_JSON)).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void cancellingAContractRemovesItsCharges() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com");
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = save(Role.CLIENT, "c1@gmail.com");
        client.setBalance(new BigDecimal("500"));
        users.saveAndFlush(client);
        String id = submit(client);
        mockMvc.perform(post("/api/contracts/" + id + "/approve").header("Authorization", bearer(support))).andExpect(status().isOk());
        mockMvc.perform(post("/api/billing/run").header("Authorization", bearer(admin))).andExpect(status().isOk()).andExpect(jsonPath("$.charged").value(1));
        em.flush();
        em.clear();
        assertThat(charges.findAllByUserIdOrderByPeriodDesc(client.getId())).hasSize(1);
        em.clear();

        mockMvc.perform(delete("/api/contracts/me").header("Authorization", bearer(client))).andExpect(status().isNoContent());
        em.flush();

        assertThat(charges.findAllByUserIdOrderByPeriodDesc(client.getId())).isEmpty();
    }

    @Test
    void staffAndAnonymousCannotCancelAContract() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");

        mockMvc.perform(delete("/api/contracts/me").header("Authorization", bearer(support))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/contracts/me")).andExpect(status().isUnauthorized());
    }
}
