package net.superinternet.backend.web;

import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.Contract;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class ProfileContractSyncTest {
    private static final String CONTRACT_JSON = """
            {"fio":"Іваненко Іван Іванович","phone":"+380501234567","email":"client@gmail.com",
             "address":"Київ, вул. Хрещатик, 1","serviceType":"INTERNET"}""";
    private static final String PROFILE_JSON = """
            {"fio":"Петренко Петро Петрович","phone":"+380671234567"}""";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private ContractRepository contracts;

    @Autowired
    private JwtService jwtService;

    private User saveClient(String email) {
        User user = new User();
        user.setEmail(email);
        user.setRole(Role.CLIENT);
        user.setPasswordHash("$2a$10$unused");
        return users.saveAndFlush(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.issue(user);
    }

    @Test
    void profileEditAlsoUpdatesNameAndPhoneInTheContract() throws Exception {
        User client = saveClient("c1@gmail.com");
        mockMvc.perform(post("/api/contracts").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(CONTRACT_JSON)).andExpect(status().isCreated());

        mockMvc.perform(patch("/api/users/me").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(PROFILE_JSON)).andExpect(status().isOk());

        Contract contract = contracts.findByUserId(client.getId()).orElseThrow();
        assertThat(contract.getFio()).isEqualTo("Петренко Петро Петрович");
        assertThat(contract.getPhone()).isEqualTo("+380671234567");
        // Email and address are not part of the profile and stay as they were
        assertThat(contract.getEmail()).isEqualTo("client@gmail.com");
        assertThat(contract.getAddress()).isEqualTo("Київ, вул. Хрещатик, 1");
    }

    @Test
    void profileEditWithoutAContractStillWorks() throws Exception {
        User client = saveClient("c1@gmail.com");

        mockMvc.perform(patch("/api/users/me").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(PROFILE_JSON)).andExpect(status().isOk());

        assertThat(contracts.findByUserId(client.getId())).isEmpty();
    }

    @Test
    void firstContractFillsEmptyProfileOfAGoogleAccount() throws Exception {
        User client = saveClient("g1@gmail.com");
        assertThat(client.getFio()).isNull();

        mockMvc.perform(post("/api/contracts").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(CONTRACT_JSON)).andExpect(status().isCreated());

        User reloaded = users.findById(client.getId()).orElseThrow();
        assertThat(reloaded.getFio()).isEqualTo("Іваненко Іван Іванович");
        assertThat(reloaded.getPhone()).isEqualTo("+380501234567");
    }

    @Test
    void firstContractDoesNotOverwriteAnExistingProfile() throws Exception {
        User client = saveClient("c1@gmail.com");
        client.setFio("Петренко Петро Петрович");
        client.setPhone("+380671234567");
        users.saveAndFlush(client);

        mockMvc.perform(post("/api/contracts").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content(CONTRACT_JSON)).andExpect(status().isCreated());

        User reloaded = users.findById(client.getId()).orElseThrow();
        assertThat(reloaded.getFio()).isEqualTo("Петренко Петро Петрович");
        assertThat(reloaded.getPhone()).isEqualTo("+380671234567");
    }
}
