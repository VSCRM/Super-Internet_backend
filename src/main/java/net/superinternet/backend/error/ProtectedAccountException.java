package net.superinternet.backend.error;

public class ProtectedAccountException extends RuntimeException {
    public ProtectedAccountException() {
        super("Administrator accounts cannot be deleted");
    }
}
