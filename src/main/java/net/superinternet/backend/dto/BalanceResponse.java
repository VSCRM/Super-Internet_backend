package net.superinternet.backend.dto;

import net.superinternet.backend.entity.User;

import java.math.BigDecimal;
import java.time.Instant;

public record BalanceResponse(BigDecimal balance, String currency, Instant lastPaymentDate, boolean recurring) {
    public static BalanceResponse from(User user) {
        return new BalanceResponse(user.getBalance(), "UAH", user.getLastPaymentDate(), user.isRecurring());
    }
}
