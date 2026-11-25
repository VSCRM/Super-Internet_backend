package net.superinternet.backend.web;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.*;
import net.superinternet.backend.repository.ChargeRepository;
import net.superinternet.backend.repository.ContractRepository;
import net.superinternet.backend.repository.PaymentRepository;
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
class AccountDeletionTest {
    @PersistenceContext
    private EntityManager em;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private ContractRepository contracts;

    @Autowired
    private PaymentRepository payments;

    @Autowired
    private ChargeRepository charges;

    @Autowired
    private JwtService jwtService;

    private int equipmentSeq = 700000;

    private User save(Role role, String email) {
        User user = new User();
        user.setEmail(email);
        user.setRole(role);
        user.setPasswordHash("$2a$10$unused");
        return users.saveAndFlush(user);
    }

    private Contract activeContract(User user) {
        Contract contract = new Contract();
        contract.setUser(user);
        contract.setFio("Петренко Петро Петрович");
        contract.setPhone("+380501234567");
        contract.setEmail(user.getEmail());
        contract.setAddress("Kyiv, Main St 1");
        contract.setServiceType(ServiceType.INTERNET);
        contract.setEquipmentId("EQ" + equipmentSeq++);
        contract.setStatus(ContractStatus.ACTIVE);
        return contracts.saveAndFlush(contract);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.issue(user);
    }

    // Gives the client a contract, a payment, a tariff charge and a chat message, then empties the persistence
    // context so that the deletion starts from what is really in the database
    private User clientWithHistory(User admin, User support) throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        activeContract(client);
        mockMvc.perform(post("/api/payments").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"amount\":400}")).andExpect(status().isCreated());
        mockMvc.perform(post("/api/billing/run").header("Authorization", bearer(admin))).andExpect(status().isOk()).andExpect(jsonPath("$.charged").value(1));
        mockMvc.perform(post("/api/chat/clients/" + client.getId() + "/messages").header("Authorization",
                bearer(support)).contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"hello\"}")).andExpect(status().isCreated());
        em.flush();
        em.clear();
        return client;
    }

    @Test
    void clientDeletesOwnAccountTogetherWithAllItsData() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com");
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = clientWithHistory(admin, support);
        assertThat(payments.findAllByUserIdOrderByCreatedAtDesc(client.getId())).hasSize(1);
        assertThat(charges.findAllByUserIdOrderByPeriodDesc(client.getId())).hasSize(1);
        em.clear();

        mockMvc.perform(delete("/api/users/me").header("Authorization", bearer(client))).andExpect(status().isNoContent());
        em.flush();

        assertThat(users.existsById(client.getId())).isFalse();
        assertThat(contracts.existsByUserId(client.getId())).isFalse();
        assertThat(payments.findAllByUserIdOrderByCreatedAtDesc(client.getId())).isEmpty();
        assertThat(charges.findAllByUserIdOrderByPeriodDesc(client.getId())).isEmpty();
    }

    @Test
    void tokenOfADeletedAccountIsRejected() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        em.flush();
        em.clear();

        mockMvc.perform(delete("/api/users/me").header("Authorization", bearer(client))).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(client))).andExpect(status().isUnauthorized());
    }

    @Test
    void staffAndAnonymousCannotUseTheSelfServiceDeletion() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User admin = save(Role.ADMIN, "a1@gmail.com");

        mockMvc.perform(delete("/api/users/me").header("Authorization", bearer(support))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/users/me").header("Authorization", bearer(admin))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/users/me")).andExpect(status().isUnauthorized());

        assertThat(users.existsById(support.getId())).isTrue();
        assertThat(users.existsById(admin.getId())).isTrue();
    }

    @Test
    void adminDeletesAClient() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com");
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = clientWithHistory(admin, support);

        mockMvc.perform(delete("/api/users/" + client.getId()).header("Authorization", bearer(admin))).andExpect(status().isNoContent());
        em.flush();

        assertThat(users.existsById(client.getId())).isFalse();
        assertThat(contracts.existsByUserId(client.getId())).isFalse();
        assertThat(payments.findAllByUserIdOrderByCreatedAtDesc(client.getId())).isEmpty();
    }

    @Test
    void deletedSupportAccountKeepsItsMessagesInTheClientThread() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com");
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = clientWithHistory(admin, support);

        mockMvc.perform(delete("/api/users/" + support.getId()).header("Authorization", bearer(admin))).andExpect(status().isNoContent());

        assertThat(users.existsById(support.getId())).isFalse();
        mockMvc.perform(get("/api/chat/messages").header("Authorization", bearer(client))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].body").value("hello")).andExpect(jsonPath("$[0].senderId").doesNotExist());
    }

    @Test
    void administratorsAreProtected() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com");
        User otherAdmin = save(Role.ADMIN, "a2@gmail.com");

        mockMvc.perform(delete("/api/users/" + otherAdmin.getId()).header("Authorization", bearer(admin))).andExpect(status().isConflict());
        mockMvc.perform(delete("/api/users/" + admin.getId()).header("Authorization", bearer(admin))).andExpect(status().isConflict());

        assertThat(users.existsById(admin.getId())).isTrue();
        assertThat(users.existsById(otherAdmin.getId())).isTrue();
    }

    @Test
    void onlyAdminCanDeleteOtherAccounts() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(delete("/api/users/" + client.getId()).header("Authorization", bearer(support))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/users/" + client.getId()).header("Authorization", bearer(client))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/users/" + client.getId())).andExpect(status().isUnauthorized());

        assertThat(users.existsById(client.getId())).isTrue();
    }

    @Test
    void deletingAnUnknownUserIsNotFound() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com");

        mockMvc.perform(delete("/api/users/999999").header("Authorization", bearer(admin))).andExpect(status().isNotFound());
    }
}
