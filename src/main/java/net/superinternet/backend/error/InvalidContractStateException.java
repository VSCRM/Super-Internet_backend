package net.superinternet.backend.error;

public class InvalidContractStateException extends RuntimeException {
    public InvalidContractStateException() {
        super("Only a pending contract can be approved");
    }
}
