package net.superinternet.backend.web;

import com.jayway.jsonpath.JsonPath;
import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.EquipmentStatus;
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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class ContractFlowTest {
    private static final String CONTRACT_JSON = """
            {"fio":"Іваненко Іван Іванович","phone":"+380501234567","email":"Client@Gmail.com",
             "address":"Київ, вул. Хрещатик, 1","serviceType":"INTERNET"}""";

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

    private String submit(User client) throws Exception {
        String body =
                mockMvc.perform(post("/api/contracts").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(CONTRACT_JSON)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    @Test
    void clientSubmitsPendingContractWithServerSideEquipmentId() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(post("/api/contracts").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(CONTRACT_JSON)).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING")).andExpect(jsonPath("$.userId").value(client.getId().intValue())).andExpect(jsonPath("$.email").value("client@gmail.com")).andExpect(jsonPath("$.equipmentId").value(org.hamcrest.Matchers.startsWith("EQ")));
    }

    @Test
    void clientCannotChooseStatusOrEquipmentId() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        String sneaky = CONTRACT_JSON.replace("}", ",\"status\":\"ACTIVE\",\"equipmentId\":\"EQ1\"}");

        mockMvc.perform(post("/api/contracts").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(sneaky)).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING")).andExpect(jsonPath("$.equipmentId").value(org.hamcrest.Matchers.not("EQ1")));
    }

    @Test
    void secondContractFromSameClientIsConflict() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        submit(client);

        mockMvc.perform(post("/api/contracts").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(CONTRACT_JSON)).andExpect(status().isConflict());
    }

    @Test
    void invalidFieldsAreReported() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(post("/api/contracts").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"fio\":\"Іван\",\"phone\":\"1\",\"email\":\"x\",\"address\":\"\"}")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.fio").exists()).andExpect(jsonPath("$.fieldErrors.phone").exists()).andExpect(jsonPath("$.fieldErrors.email").exists()).andExpect(jsonPath("$.fieldErrors.address").exists()).andExpect(jsonPath("$.fieldErrors.serviceType").exists());
    }

    @Test
    void supportAndAnonymousCannotSubmit() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");

        mockMvc.perform(post("/api/contracts").header("Authorization", bearer(support)).contentType(MediaType.APPLICATION_JSON).content(CONTRACT_JSON)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/contracts").contentType(MediaType.APPLICATION_JSON).content(CONTRACT_JSON)).andExpect(status().isUnauthorized());
    }

    @Test
    void clientSeesOnlyOwnContract() throws Exception {
        User first = save(Role.CLIENT, "c1@gmail.com");
        User second = save(Role.CLIENT, "c2@gmail.com");
        submit(first);

        mockMvc.perform(get("/api/contracts/me").header("Authorization", bearer(first))).andExpect(status().isOk()).andExpect(jsonPath("$.userId").value(first.getId().intValue()));
        mockMvc.perform(get("/api/contracts/me").header("Authorization", bearer(second))).andExpect(status().isNotFound());
    }

    @Test
    void clientCannotListContracts() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(get("/api/contracts").header("Authorization", bearer(client))).andExpect(status().isForbidden());
    }

    @Test
    void supportListsAndFiltersByStatus() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        String firstId = submit(save(Role.CLIENT, "c1@gmail.com"));
        submit(save(Role.CLIENT, "c2@gmail.com"));
        mockMvc.perform(post("/api/contracts/" + firstId + "/approve").header("Authorization", bearer(support))).andExpect(status().isOk());

        mockMvc.perform(get("/api/contracts").header("Authorization", bearer(support))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/contracts").param("status", "PENDING").header("Authorization", bearer(support))).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    void approvalActivatesContractAndConnectsClient() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = save(Role.CLIENT, "c1@gmail.com");
        String id = submit(client);

        mockMvc.perform(post("/api/contracts/" + id + "/approve").header("Authorization", bearer(support))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));

        User reloaded = users.findById(client.getId()).orElseThrow();
        assertThat(reloaded.isConnectionApproved()).isTrue();
        assertThat(reloaded.getEquipmentStatus()).isEqualTo(EquipmentStatus.PENDING);
    }

    @Test
    void approvingTwiceIsConflict() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        String id = submit(save(Role.CLIENT, "c1@gmail.com"));
        mockMvc.perform(post("/api/contracts/" + id + "/approve").header("Authorization", bearer(support))).andExpect(status().isOk());

        mockMvc.perform(post("/api/contracts/" + id + "/approve").header("Authorization", bearer(support))).andExpect(status().isConflict());
    }

    @Test
    void clientCannotApproveOwnContract() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        String id = submit(client);

        mockMvc.perform(post("/api/contracts/" + id + "/approve").header("Authorization", bearer(client))).andExpect(status().isForbidden());
    }

    @Test
    void approvingUnknownContractIsNotFound() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");

        mockMvc.perform(post("/api/contracts/" + UUID.randomUUID() + "/approve").header("Authorization",
                bearer(support))).andExpect(status().isNotFound());
    }
}
