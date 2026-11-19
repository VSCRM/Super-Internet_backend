package net.superinternet.backend.service;

import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.entity.GatewayType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Log4j2
@Component
public class MockPaymentGateway implements PaymentGateway {
    @Override
    public GatewayReceipt charge(Long userId, BigDecimal amount) {
        String transactionId = "MOCK-" + UUID.randomUUID();
        log.debug("Mock gateway approved {} UAH for user id={}", amount, userId);
        return new GatewayReceipt(transactionId, GatewayType.MOCK);
    }
}
