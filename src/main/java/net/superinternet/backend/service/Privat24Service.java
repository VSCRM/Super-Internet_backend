package net.superinternet.backend.service;

import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.dto.CheckoutResponse;
import net.superinternet.backend.dto.TopUpRequest;
import net.superinternet.backend.entity.GatewayType;
import net.superinternet.backend.entity.PaymentOrder;
import net.superinternet.backend.entity.PaymentOrderStatus;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.error.InvalidPaymentCallbackException;
import net.superinternet.backend.error.PaymentNotConfiguredException;
import net.superinternet.backend.error.UserNotFoundException;
import net.superinternet.backend.repository.PaymentOrderRepository;
import net.superinternet.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

// Real card payment through LiqPay, the payment gateway of PrivatBank. The card is entered on the bank's page, so card
// data never reaches this server. Two steps: checkout() builds the payment link, handleCallback() credits the balance
// when the bank confirms the payment
@Log4j2
@Service
public class Privat24Service {
    private static final String CHECKOUT_URL = "https://www.liqpay.ua/api/3/checkout/";
    private static final String CURRENCY = "UAH";

    private final PaymentOrderRepository orders;
    private final UserRepository users;
    private final PaymentService paymentService;
    private final String publicKey;
    private final String privateKey;
    private final String callbackUrl;
    private final boolean sandbox;
    private final String resultUrl;

    public Privat24Service(PaymentOrderRepository orders, UserRepository users, PaymentService paymentService,
                           @Value("${app.payment.liqpay.public-key:}") String publicKey,
                           @Value("${app.payment.liqpay.private-key:}") String privateKey,
                           @Value("${app.payment.liqpay.callback-url:}") String callbackUrl,
                           @Value("${app.payment.liqpay.sandbox:true}") boolean sandbox,
                           @Value("${app.frontend-url}") String frontendUrl) {
        this.orders = orders;
        this.users = users;
        this.paymentService = paymentService;
        this.publicKey = publicKey.trim();
        this.privateKey = privateKey.trim();
        this.callbackUrl = callbackUrl.trim();
        this.sandbox = sandbox;
        this.resultUrl = frontendUrl.replaceAll("/+$", "") + "/account?payment=return";
    }

    @Transactional
    public CheckoutResponse checkout(Long userId, TopUpRequest request) {
        if (!isConfigured())
            throw new PaymentNotConfiguredException();

        User user = users.findById(userId).orElseThrow(UserNotFoundException::new);
        PaymentOrder order = new PaymentOrder();
        order.setUser(user);
        order.setAmount(request.amount().setScale(2, RoundingMode.HALF_UP));
        order.setRecurring(request.recurring());
        orders.saveAndFlush(order);

        String data = Base64.getEncoder().encodeToString(checkoutJson(order).getBytes(StandardCharsets.UTF_8));
        String url = CHECKOUT_URL + "?data=" + encode(data) + "&signature=" + encode(sign(data));

        log.info("Privat24 payment {} of {} UAH started by user id={}", order.getId(), order.getAmount(), userId);
        return new CheckoutResponse(url);
    }

    // Called by the bank (server to server). Anyone can send a request here, so the signature is checked first
    @Transactional
    public void handleCallback(String data, String signature) {
        if (!isConfigured())
            throw new PaymentNotConfiguredException();
        if (!signatureMatches(data, signature))
            throw new InvalidPaymentCallbackException();

        Map<String, Object> body = parse(data);
        UUID orderId = orderIdOf(body);
        PaymentOrder order = orderId == null ? null: orders.findByIdForUpdate(orderId).orElse(null);
        if (order == null) {
            log.warn("Privat24 callback for an unknown order {}", body.get("order_id"));
            return;
        }
        // The bank repeats a callback until it gets 200: a repeated one must change nothing
        if (order.getStatus() != PaymentOrderStatus.PENDING) {
            log.info("Privat24 callback for order {} ignored, it is already {}", orderId, order.getStatus());
            return;
        }

        String status = String.valueOf(body.get("status"));
        if (isPaid(status)) {
            confirm(order, body);
        } else if (status.equals("failure") || status.equals("error")) {
            order.setStatus(PaymentOrderStatus.FAILED);
            log.info("Privat24 payment {} failed with status {}", orderId, status);
        }
        // Any other status (processing, wait_accept, ...) is not final: the order stays PENDING for the next callback
    }

    private void confirm(PaymentOrder order, Map<String, Object> body) {
        // The amount and the currency come from the bank. They must match what this server asked for
        if (!CURRENCY.equals(String.valueOf(body.get("currency"))) || !sameAmount(order.getAmount(), body.get("amount"))) {
            order.setStatus(PaymentOrderStatus.FAILED);
            log.error("Privat24 callback for order {} has amount {} {}, expected {} {}. Not credited", order.getId(),
                    body.get("amount"), body.get("currency"), order.getAmount(), CURRENCY);
            return;
        }

        User user = users.findByIdForUpdate(order.getUser().getId()).orElseThrow(UserNotFoundException::new);
        Object paymentId = body.get("payment_id");
        String transactionId = "LIQPAY-" + (paymentId == null ? order.getId(): paymentId);
        paymentService.credit(user, order.getAmount(), new GatewayReceipt(transactionId, GatewayType.PRIVATBANK),
                order.getRecurring());
        order.setStatus(PaymentOrderStatus.PAID);
        order.setPaidAt(Instant.now());
    }

    // "sandbox" is the success status of a test payment: it counts only while the server runs in test mode
    private boolean isPaid(String status) {
        return status.equals("success") || (sandbox && status.equals("sandbox"));
    }

    private boolean isConfigured() {
        return !publicKey.isEmpty() && !privateKey.isEmpty() && !callbackUrl.isEmpty();
    }

    private String checkoutJson(PaymentOrder order) {
        return "{\"version\":3,\"public_key\":\"" + escape(publicKey) + "\",\"action\":\"pay\",\"amount\":"
                + order.getAmount().toPlainString() + ",\"currency\":\"" + CURRENCY
                + "\",\"description\":\"Super Internet balance top-up\",\"order_id\":\"" + order.getId()
                + "\",\"language\":\"uk\",\"result_url\":\"" + escape(resultUrl) + "\",\"server_url\":\""
                + escape(callbackUrl) + "\"" + (sandbox ? ",\"sandbox\":1": "") + "}";
    }

    // LiqPay signature: base64(sha1(private_key + data + private_key))
    String sign(String data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1")
                    .digest((privateKey + data + privateKey).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 is not available", e);
        }
    }

    private boolean signatureMatches(String data, String signature) {
        // Constant-time comparison: the response time must not reveal how many characters were right
        return MessageDigest.isEqual(sign(data).getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8));
    }

    private Map<String, Object> parse(String data) {
        try {
            String json = new String(Base64.getDecoder().decode(data), StandardCharsets.UTF_8);
            return JsonParserFactory.getJsonParser().parseMap(json);
        } catch (RuntimeException e) {
            // The signature is valid, so the data is the bank's own. Still, a broken body must not become a 500
            throw new InvalidPaymentCallbackException();
        }
    }

    private static UUID orderIdOf(Map<String, Object> body) {
        try {
            return UUID.fromString(String.valueOf(body.get("order_id")));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static boolean sameAmount(BigDecimal expected, Object received) {
        try {
            return expected.compareTo(new BigDecimal(String.valueOf(received))) == 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
