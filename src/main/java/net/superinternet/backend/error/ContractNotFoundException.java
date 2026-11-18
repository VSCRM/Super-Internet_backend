package net.superinternet.backend.error;

public class ContractNotFoundException extends RuntimeException {
    public ContractNotFoundException() {
        super("Contract not found");
    }
}
