package net.superinternet.backend.error;

public class PaymentNotConfiguredException extends RuntimeException {
    public PaymentNotConfiguredException() {
        super("Privat24 payment is not configured on the server");
    }
}
