package net.superinternet.backend.error;

// One message for every failure (wrong, expired, locked, unknown email) so nothing leaks to an attacker
public class InvalidRecoveryCodeException extends RuntimeException {
    public InvalidRecoveryCodeException() {
        super("Invalid or expired recovery code");
    }
}
