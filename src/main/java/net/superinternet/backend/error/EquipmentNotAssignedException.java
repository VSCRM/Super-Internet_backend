package net.superinternet.backend.error;

public class EquipmentNotAssignedException extends RuntimeException {
    public EquipmentNotAssignedException() {
        super("Equipment is not assigned yet: the client's contract has not been approved");
    }
}
