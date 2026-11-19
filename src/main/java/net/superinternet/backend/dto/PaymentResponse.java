package net.superinternet.backend.dto;

import net.superinternet.backend.entity.GatewayType;
import net.superinternet.backend.entity.Payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(UUID id, Long userId, BigDecimal amount, BigDecimal balanceAfter, String currency,
                              GatewayType gateway, String transactionId, Instant createdAt) {
    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getUser().getId(), p.getAmount(), p.getBalanceAfter(), "UAH",
                p.getGateway(), p.getTransactionId(), p.getCreatedAt());
    }
}
