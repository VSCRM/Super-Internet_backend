package net.superinternet.backend.error;

public class WrongPasswordException extends RuntimeException {
    public WrongPasswordException() {
        super("Current password is wrong");
    }
}
