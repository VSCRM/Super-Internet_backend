package net.superinternet.backend.error;

public class ContractAlreadyExistsException extends RuntimeException {
    public ContractAlreadyExistsException() {
        super("Client already has a contract");
    }
}
