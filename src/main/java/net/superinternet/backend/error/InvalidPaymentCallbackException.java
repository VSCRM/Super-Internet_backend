package net.superinternet.backend.error;

public class InvalidPaymentCallbackException extends RuntimeException {
    public InvalidPaymentCallbackException() {
        super("Payment callback has an invalid signature");
    }
}
