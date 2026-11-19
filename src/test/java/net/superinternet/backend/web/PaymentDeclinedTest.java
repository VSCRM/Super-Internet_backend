package net.superinternet.backend.web;

import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.error.PaymentDeclinedException;
import net.superinternet.backend.repository.PaymentRepository;
import net.superinternet.backend.repository.UserRepository;
import net.superinternet.backend.security.JwtService;
import net.superinternet.backend.service.PaymentGateway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class PaymentDeclinedTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PaymentRepository payments;

    @Autowired
    private JwtService jwtService;
    
    @MockitoBean
    private PaymentGateway gateway;

    @Test
    void declinedPaymentIsPaymentRequiredAndChangesNothing() throws Exception {
        User client = new User();
        client.setEmail("c1@gmail.com");
        client.setRole(Role.CLIENT);
        client.setPasswordHash("$2a$10$unused");
        client = users.saveAndFlush(client);
        when(gateway.charge(any(), any())).thenThrow(new PaymentDeclinedException());

        mockMvc.perform(post("/api/payments").header("Authorization", "Bearer " + jwtService.issue(client)).contentType(MediaType.APPLICATION_JSON).content("{\"amount\":100}")).andExpect(status().isPaymentRequired()).andExpect(jsonPath("$.title").value("Payment Declined"));

        assertThat(users.findById(client.getId()).orElseThrow().getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(payments.count()).isZero();
    }
}
