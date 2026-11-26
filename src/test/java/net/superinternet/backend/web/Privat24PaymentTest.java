package net.superinternet.backend.web;

import com.jayway.jsonpath.JsonPath;
import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.*;
import net.superinternet.backend.repository.PaymentOrderRepository;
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
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.payment.liqpay.public-key=sandbox_public",
        "app.payment.liqpay.private-key=sandbox_private",
        "app.payment.liqpay.callback-url=https://shop.example.com/api/payments/privat24/callback",
        "app.payment.liqpay.sandbox=true"})
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class Privat24PaymentTest {
    private static final String PRIVATE_KEY = "sandbox_private";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PaymentOrderRepository orders;

    @Autowired
    private PaymentRepository payments;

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

    // The same formula as the bank's: base64(sha1(private_key + data + private_key))
    private static String sign(String data) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-1")
                .digest((PRIVATE_KEY + data + PRIVATE_KEY).getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(digest);
    }

    private static String queryParam(String url, String name) {
        return URLDecoder.decode(UriComponentsBuilder.fromUriString(url).build().getQueryParams().getFirst(name),
                StandardCharsets.UTF_8);
    }

    private String startCheckout(User client, String body) throws Exception {
        String response = mockMvc.perform(post("/api/payments/privat24/checkout")
                        .header("Authorization", bearer(client))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.paymentUrl");
    }

    private String orderIdOf(String paymentUrl) {
        String json = new String(Base64.getDecoder().decode(queryParam(paymentUrl, "data")), StandardCharsets.UTF_8);
        return JsonPath.read(json, "$.order_id");
    }

    private void callback(String json, String signature, int expectedStatus) throws Exception {
        String data = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(post("/api/payments/privat24/callback").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("data", data).param("signature", signature == null ? sign(data): signature))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isEqualTo(expectedStatus));
    }

    private void callback(String json) throws Exception {
        callback(json, null, 200);
    }

    private static String bankJson(String orderId, String status, String amount) {
        return "{\"status\":\"" + status + "\",\"order_id\":\"" + orderId + "\",\"amount\":" + amount
                + ",\"currency\":\"UAH\",\"payment_id\":987654321}";
    }

    @Test
    void checkoutReturnsASignedLinkToThePageOfTheBank() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        String url = startCheckout(client, "{\"amount\":250.00,\"recurring\":false}");

        assertThat(url).startsWith("https://www.liqpay.ua/api/3/checkout/?data=");
        String data = queryParam(url, "data");
        assertThat(queryParam(url, "signature")).isEqualTo(sign(data));
        String json = new String(Base64.getDecoder().decode(data), StandardCharsets.UTF_8);
        assertThat(JsonPath.<Integer>read(json, "$.version")).isEqualTo(3);
        assertThat(JsonPath.<String>read(json, "$.public_key")).isEqualTo("sandbox_public");
        assertThat(JsonPath.<String>read(json, "$.action")).isEqualTo("pay");
        assertThat(JsonPath.<Number>read(json, "$.amount").doubleValue()).isEqualTo(250.0);
        assertThat(JsonPath.<String>read(json, "$.currency")).isEqualTo("UAH");
        assertThat(JsonPath.<Integer>read(json, "$.sandbox")).isEqualTo(1);
        assertThat(JsonPath.<String>read(json, "$.server_url"))
                .isEqualTo("https://shop.example.com/api/payments/privat24/callback");
        assertThat(JsonPath.<String>read(json, "$.result_url")).isNotBlank();
    }

    @Test
    void checkoutCreatesAPendingOrderAndDoesNotTouchTheBalance() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        String url = startCheckout(client, "{\"amount\":250.00,\"recurring\":true}");

        PaymentOrder order = orders.findById(UUID.fromString(orderIdOf(url))).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(PaymentOrderStatus.PENDING);
        assertThat(order.getAmount()).isEqualByComparingTo("250.00");
        assertThat(order.getUser().getId()).isEqualTo(client.getId());
        User reloaded = users.findById(client.getId()).orElseThrow();
        assertThat(reloaded.getBalance()).isEqualByComparingTo("0");
        assertThat(reloaded.isRecurring()).isFalse();
        assertThat(payments.findAllByUserIdOrderByCreatedAtDesc(client.getId())).isEmpty();
    }

    @Test
    void confirmedPaymentCreditsTheBalanceAndAppliesTheRecurringChoice() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        String orderId = orderIdOf(startCheckout(client, "{\"amount\":250.00,\"recurring\":true}"));

        callback(bankJson(orderId, "success", "250.0"));

        User reloaded = users.findById(client.getId()).orElseThrow();
        assertThat(reloaded.getBalance()).isEqualByComparingTo("250.00");
        assertThat(reloaded.isRecurring()).isTrue();
        List<Payment> history = payments.findAllByUserIdOrderByCreatedAtDesc(client.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getGateway()).isEqualTo(GatewayType.PRIVATBANK);
        assertThat(history.get(0).getTransactionId()).isEqualTo("LIQPAY-987654321");
        assertThat(history.get(0).getBalanceAfter()).isEqualByComparingTo("250.00");
        assertThat(orders.findById(UUID.fromString(orderId)).orElseThrow().getStatus())
                .isEqualTo(PaymentOrderStatus.PAID);
    }

    @Test
    void theSameCallbackTwiceCreditsOnlyOnce() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        String orderId = orderIdOf(startCheckout(client, "{\"amount\":100.00}"));

        callback(bankJson(orderId, "success", "100"));
        callback(bankJson(orderId, "success", "100"));

        assertThat(users.findById(client.getId()).orElseThrow().getBalance()).isEqualByComparingTo("100.00");
        assertThat(payments.findAllByUserIdOrderByCreatedAtDesc(client.getId())).hasSize(1);
    }

    @Test
    void theSandboxStatusCountsAsPaidInTestMode() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        String orderId = orderIdOf(startCheckout(client, "{\"amount\":100.00}"));

        callback(bankJson(orderId, "sandbox", "100"));

        assertThat(users.findById(client.getId()).orElseThrow().getBalance()).isEqualByComparingTo("100.00");
    }

    @Test
    void callbackWithAWrongSignatureIsRejectedAndCreditsNothing() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        String orderId = orderIdOf(startCheckout(client, "{\"amount\":100.00}"));

        callback(bankJson(orderId, "success", "100"), "AAAAAAAAAAAAAAAAAAAAAAAAAAA=", 400);

        assertThat(users.findById(client.getId()).orElseThrow().getBalance()).isEqualByComparingTo("0");
        assertThat(orders.findById(UUID.fromString(orderId)).orElseThrow().getStatus())
                .isEqualTo(PaymentOrderStatus.PENDING);
    }

    @Test
    void callbackWithADifferentAmountIsNotCredited() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        String orderId = orderIdOf(startCheckout(client, "{\"amount\":250.00}"));

        callback(bankJson(orderId, "success", "1"));

        assertThat(users.findById(client.getId()).orElseThrow().getBalance()).isEqualByComparingTo("0");
        assertThat(payments.findAllByUserIdOrderByCreatedAtDesc(client.getId())).isEmpty();
        assertThat(orders.findById(UUID.fromString(orderId)).orElseThrow().getStatus())
                .isEqualTo(PaymentOrderStatus.FAILED);
    }

    @Test
    void failedPaymentMarksTheOrderAndCreditsNothing() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        String orderId = orderIdOf(startCheckout(client, "{\"amount\":100.00}"));

        callback(bankJson(orderId, "failure", "100"));

        assertThat(users.findById(client.getId()).orElseThrow().getBalance()).isEqualByComparingTo("0");
        assertThat(orders.findById(UUID.fromString(orderId)).orElseThrow().getStatus())
                .isEqualTo(PaymentOrderStatus.FAILED);
    }

    @Test
    void notFinalStatusKeepsTheOrderPendingUntilTheNextCallback() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        String orderId = orderIdOf(startCheckout(client, "{\"amount\":100.00}"));

        callback(bankJson(orderId, "processing", "100"));
        assertThat(users.findById(client.getId()).orElseThrow().getBalance()).isEqualByComparingTo("0");

        callback(bankJson(orderId, "success", "100"));
        assertThat(users.findById(client.getId()).orElseThrow().getBalance()).isEqualByComparingTo("100.00");
    }

    @Test
    void callbackForAnUnknownOrderIsAcceptedAndIgnored() throws Exception {
        callback(bankJson(UUID.randomUUID().toString(), "success", "100"));
        callback(bankJson("not-a-uuid", "success", "100"));
    }

    @Test
    void checkoutIsOnlyForClients() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");

        mockMvc.perform(post("/api/payments/privat24/checkout").header("Authorization", bearer(support))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":100.00}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/payments/privat24/checkout").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":100.00}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void checkoutValidatesTheAmount() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");

        mockMvc.perform(post("/api/payments/privat24/checkout").header("Authorization", bearer(client))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.amount").exists());
        assertThat(orders.count()).isZero();
    }

    @Test
    void creditedPaymentSettlesTheAmountAsADecimal() throws Exception {
        User client = save(Role.CLIENT, "c1@gmail.com");
        client.setBalance(new BigDecimal("10.50"));
        users.saveAndFlush(client);
        String orderId = orderIdOf(startCheckout(client, "{\"amount\":99.99}"));

        callback(bankJson(orderId, "success", "99.99"));

        assertThat(users.findById(client.getId()).orElseThrow().getBalance()).isEqualByComparingTo("110.49");
    }
}
