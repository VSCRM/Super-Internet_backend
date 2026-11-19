package net.superinternet.backend.service;

import java.math.BigDecimal;

public interface PaymentGateway {
    GatewayReceipt charge(Long userId, BigDecimal amount);
}
