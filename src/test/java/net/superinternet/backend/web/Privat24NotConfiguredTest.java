package net.superinternet.backend.web;

import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.repository.PaymentOrderRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// No LIQPAY_* keys: the real payment is switched off and says so, instead of pretending to work
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class Privat24NotConfiguredTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PaymentOrderRepository orders;

    @Autowired
    private JwtService jwtService;

    @Test
    void checkoutAnswersNotImplementedAndCreatesNoOrder() throws Exception {
        User client = new User();
        client.setEmail("c1@gmail.com");
        client.setRole(Role.CLIENT);
        client.setPasswordHash("$2a$10$unused");
        users.saveAndFlush(client);

        mockMvc.perform(post("/api/payments/privat24/checkout")
                        .header("Authorization", "Bearer " + jwtService.issue(client))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":100.00}"))
                .andExpect(status().isNotImplemented());

        assertThat(orders.count()).isZero();
    }

    @Test
    void callbackAnswersNotImplemented() throws Exception {
        mockMvc.perform(post("/api/payments/privat24/callback").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("data", "e30=").param("signature", "x"))
                .andExpect(status().isNotImplemented());
    }
}
