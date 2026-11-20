package net.superinternet.backend.dto;

import net.superinternet.backend.entity.Charge;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ChargeResponse(UUID id, UUID contractId, LocalDate period, BigDecimal amount, BigDecimal balanceAfter,
                             String currency, Instant createdAt) {
    public static ChargeResponse from(Charge c) {
        return new ChargeResponse(c.getId(), c.getContract().getId(), c.getPeriod(), c.getAmount(),
                c.getBalanceAfter(), "UAH", c.getCreatedAt());
    }
}
