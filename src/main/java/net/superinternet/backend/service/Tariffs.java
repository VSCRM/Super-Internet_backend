package net.superinternet.backend.service;

import net.superinternet.backend.entity.ServiceType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class Tariffs {
    private final BigDecimal internet;
    private final BigDecimal internetTv;

    public Tariffs(@Value("${app.billing.price.internet}") BigDecimal internet, @Value("${app.billing.price" +
                                                                                               ".internet-tv}") BigDecimal internetTv) {
        this.internet = requirePositive(internet, "app.billing.price.internet");
        this.internetTv = requirePositive(internetTv, "app.billing.price.internet-tv");
    }

    public BigDecimal priceOf(ServiceType type) {
        return switch (type) {
            case INTERNET -> internet;
            case INTERNET_TV -> internetTv;
        };
    }

    // A zero or negative price would credit money instead of charging it
    private static BigDecimal requirePositive(BigDecimal value, String name) {
        if (value.signum() <= 0)
            throw new IllegalStateException(name + " must be greater than 0");
        return value;
    }
}
