package net.superinternet.backend.web;

import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.*;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class BillingFlowTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private ContractRepository contracts;

    @Autowired
    private ChargeRepository charges;

    @Autowired
    private JwtService jwtService;

    private int equipmentSeq = 100000;

    private User save(Role role, String email, String balance) {
        User user = new User();
        user.setEmail(email);
        user.setRole(role);
        user.setPasswordHash("$2a$10$unused");
        user.setBalance(new BigDecimal(balance));
        return users.saveAndFlush(user);
    }

    private Contract contract(User user, ServiceType type, ContractStatus status) {
        Contract contract = new Contract();
        contract.setUser(user);
        contract.setFio("Петренко Петро Петрович");
        contract.setPhone("+380501234567");
        contract.setEmail(user.getEmail());
        contract.setAddress("Kyiv, Main St 1");
        contract.setServiceType(type);
        contract.setEquipmentId("EQ" + equipmentSeq++);
        contract.setStatus(status);
        return contracts.saveAndFlush(contract);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.issue(user);
    }

    private BigDecimal balanceOf(User user) {
        return users.findById(user.getId()).orElseThrow().getBalance();
    }

    @Test
    void runChargesActiveContractAndWritesLedger() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com", "0");
        User client = save(Role.CLIENT, "c1@gmail.com", "300");
        contract(client, ServiceType.INTERNET, ContractStatus.ACTIVE);

        mockMvc.perform(post("/api/billing/run").header("Authorization", bearer(admin))).andExpect(status().isOk()).andExpect(jsonPath("$.charged").value(1)).andExpect(jsonPath("$.debt").value(0)).andExpect(jsonPath("$.failed").value(0));

        assertThat(balanceOf(client)).isEqualByComparingTo("50");
        mockMvc.perform(get("/api/billing/charges").header("Authorization", bearer(client))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].amount").value(250)).andExpect(jsonPath("$[0].balanceAfter").value(50)).andExpect(jsonPath("$[0].currency").value("UAH"));
    }

    @Test
    void runningTwiceChargesOnlyOnce() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com", "0");
        User client = save(Role.CLIENT, "c1@gmail.com", "600");
        contract(client, ServiceType.INTERNET, ContractStatus.ACTIVE);

        mockMvc.perform(post("/api/billing/run").header("Authorization", bearer(admin))).andExpect(jsonPath("$.charged").value(1));
        mockMvc.perform(post("/api/billing/run").header("Authorization", bearer(admin))).andExpect(jsonPath("$.charged").value(0)).andExpect(jsonPath("$.skipped").value(1));

        assertThat(balanceOf(client)).isEqualByComparingTo("350");
        assertThat(charges.count()).isEqualTo(1);
    }

    @Test
    void insufficientBalanceMovesContractToDebtWithoutCharging() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com", "0");
        User client = save(Role.CLIENT, "c1@gmail.com", "100");
        Contract contract = contract(client, ServiceType.INTERNET, ContractStatus.ACTIVE);

        mockMvc.perform(post("/api/billing/run").header("Authorization", bearer(admin))).andExpect(jsonPath("$.charged").value(0)).andExpect(jsonPath("$.debt").value(1));

        assertThat(contracts.findById(contract.getId()).orElseThrow().getStatus()).isEqualTo(ContractStatus.DEBT);
        assertThat(balanceOf(client)).isEqualByComparingTo("100");
        assertThat(charges.count()).isZero();
    }

    @Test
    void internetTvCostsMore() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com", "0");
        User client = save(Role.CLIENT, "c1@gmail.com", "400");
        contract(client, ServiceType.INTERNET_TV, ContractStatus.ACTIVE);

        mockMvc.perform(post("/api/billing/run").header("Authorization", bearer(admin))).andExpect(jsonPath("$.charged").value(1));

        assertThat(balanceOf(client)).isEqualByComparingTo("50");
    }

    @Test
    void pendingContractIsNeverBilled() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com", "0");
        User client = save(Role.CLIENT, "c1@gmail.com", "1000");
        contract(client, ServiceType.INTERNET, ContractStatus.PENDING);

        mockMvc.perform(post("/api/billing/run").header("Authorization", bearer(admin))).andExpect(jsonPath("$.charged").value(0)).andExpect(jsonPath("$.debt").value(0));

        assertThat(balanceOf(client)).isEqualByComparingTo("1000");
    }

    @Test
    void topUpThatCoversTariffRestoresDebtContract() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com", "100");
        Contract contract = contract(client, ServiceType.INTERNET, ContractStatus.DEBT);

        mockMvc.perform(post("/api/payments").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"amount\":200}")).andExpect(status().isCreated()).andExpect(jsonPath("$.balanceAfter").value(300));

        assertThat(contracts.findById(contract.getId()).orElseThrow().getStatus()).isEqualTo(ContractStatus.ACTIVE);
        assertThat(balanceOf(client)).isEqualByComparingTo("50");
        assertThat(charges.count()).isEqualTo(1);
        mockMvc.perform(get("/api/contracts/me").header("Authorization", bearer(client))).andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void topUpThatDoesNotCoverTariffKeepsDebt() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com", "100");
        Contract contract = contract(client, ServiceType.INTERNET, ContractStatus.DEBT);

        mockMvc.perform(post("/api/payments").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"amount\":50}")).andExpect(status().isCreated());

        assertThat(contracts.findById(contract.getId()).orElseThrow().getStatus()).isEqualTo(ContractStatus.DEBT);
        assertThat(balanceOf(client)).isEqualByComparingTo("150");
        assertThat(charges.count()).isZero();
    }

    @Test
    void topUpOfActiveClientDoesNotCharge() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com", "0");
        contract(client, ServiceType.INTERNET, ContractStatus.ACTIVE);

        mockMvc.perform(post("/api/payments").header("Authorization", bearer(client)).contentType(MediaType.APPLICATION_JSON).content("{\"amount\":500}")).andExpect(status().isCreated());

        assertThat(balanceOf(client)).isEqualByComparingTo("500");
        assertThat(charges.count()).isZero();
    }

    @Test
    void onlyAdminRunsBillingAndOnlyClientReadsCharges() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com", "0");
        User client = save(Role.CLIENT, "c1@gmail.com", "0");

        mockMvc.perform(post("/api/billing/run").header("Authorization", bearer(support))).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/billing/run").header("Authorization", bearer(client))).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/billing/run")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/billing/charges").header("Authorization", bearer(support))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/billing/charges")).andExpect(status().isUnauthorized());
    }

    @Test
    void clientSeesOnlyOwnCharges() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com", "0");
        User first = save(Role.CLIENT, "c1@gmail.com", "300");
        User second = save(Role.CLIENT, "c2@gmail.com", "300");
        contract(first, ServiceType.INTERNET, ContractStatus.ACTIVE);

        mockMvc.perform(post("/api/billing/run").header("Authorization", bearer(admin))).andExpect(status().isOk());

        mockMvc.perform(get("/api/billing/charges").header("Authorization", bearer(second))).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/billing/charges").header("Authorization", bearer(first))).andExpect(jsonPath("$.length()").value(1));
    }
}
