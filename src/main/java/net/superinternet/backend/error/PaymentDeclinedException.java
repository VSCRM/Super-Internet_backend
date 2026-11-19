package net.superinternet.backend.error;

public class PaymentDeclinedException extends RuntimeException {
    public PaymentDeclinedException() {
        super("Payment was declined by the gateway");
    }
}
