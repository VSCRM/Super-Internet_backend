package net.superinternet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.dto.ContractResponse;
import net.superinternet.backend.dto.CreateContractRequest;
import net.superinternet.backend.dto.UpdateAddressRequest;
import net.superinternet.backend.dto.UpdateContractRequest;
import net.superinternet.backend.entity.Contract;
import net.superinternet.backend.entity.ContractStatus;
import net.superinternet.backend.entity.EquipmentStatus;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.error.ContractAlreadyExistsException;
import net.superinternet.backend.error.ContractNotFoundException;
import net.superinternet.backend.error.InvalidContractStateException;
import net.superinternet.backend.error.UserNotFoundException;
import net.superinternet.backend.repository.ContractRepository;
import net.superinternet.backend.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Log4j2
@Service
@RequiredArgsConstructor
public class ContractService {
    private final ContractRepository contracts;
    private final UserRepository users;

    @Transactional
    public ContractResponse create(Long userId, CreateContractRequest request) {
        User user = users.findById(userId).orElseThrow(UserNotFoundException::new);
        if (contracts.existsByUserId(userId))
            throw new ContractAlreadyExistsException();

        // A Google account starts without a name and phone: take them from the first contract
        if (user.getFio() == null)
            user.setFio(request.fio());
        if (user.getPhone() == null)
            user.setPhone(request.phone());

        Contract contract = new Contract();
        contract.setUser(user);
        contract.setFio(request.fio());
        contract.setPhone(request.phone());
        contract.setEmail(request.email().trim().toLowerCase(Locale.ROOT));
        contract.setAddress(request.address().trim());
        contract.setServiceType(request.serviceType());
        contract.setEquipmentId(nextEquipmentId());
        contract.setStatus(ContractStatus.PENDING);

        try {
            contracts.saveAndFlush(contract);
        } catch (DataIntegrityViolationException e) {
            // Two parallel requests from the same client: the unique user_id wins
            throw new ContractAlreadyExistsException();
        }

        log.info("Contract {} submitted by user id={}", contract.getId(), userId);
        return ContractResponse.from(contract);
    }

    @Transactional(readOnly = true)
    public ContractResponse getOwn(Long userId) {
        return contracts.findByUserId(userId).map(ContractResponse::from).orElseThrow(ContractNotFoundException::new);
    }

    @Transactional(readOnly = true)
    public List<ContractResponse> list(ContractStatus status) {
        List<Contract> found = status == null ? contracts.findAllByOrderByCreatedAtDesc():
                contracts.findAllByStatusOrderByCreatedAtDesc(status);
        return found.stream().map(ContractResponse::from).toList();
    }

    @Transactional
    public ContractResponse approve(UUID id) {
        Contract contract = contracts.findById(id).orElseThrow(ContractNotFoundException::new);
        if (contract.getStatus() != ContractStatus.PENDING)
            throw new InvalidContractStateException();

        contract.setStatus(ContractStatus.ACTIVE);
        User user = contract.getUser();
        user.setConnectionApproved(true);
        user.setEquipmentStatus(EquipmentStatus.PENDING);

        log.info("Contract {} approved for user id={}", id, user.getId());
        return ContractResponse.from(contract);
    }

    @Transactional
    public ContractResponse updateOwnAddress(Long userId, UpdateAddressRequest request) {
        Contract contract = contracts.findByUserId(userId).orElseThrow(ContractNotFoundException::new);
        contract.setAddress(request.address().trim());

        log.info("User id={} changed the address of contract {}", userId, contract.getId());
        return ContractResponse.from(contract);
    }

    @Transactional
    public ContractResponse update(UUID id, UpdateContractRequest request) {
        Contract contract = contracts.findById(id).orElseThrow(ContractNotFoundException::new);
        contract.setFio(request.fio());
        contract.setPhone(request.phone());
        contract.setEmail(request.email().trim().toLowerCase(Locale.ROOT));
        contract.setAddress(request.address().trim());

        log.info("Contract {} corrected by staff", id);
        return ContractResponse.from(contract);
    }

    // The tariff charges of the contract are removed with it (ON DELETE CASCADE). The client is no longer
    // connected, so the approval and the equipment status are reset: a new contract starts from PENDING again
    @Transactional
    public void cancelOwn(Long userId) {
        Contract contract = contracts.findByUserId(userId).orElseThrow(ContractNotFoundException::new);
        User user = contract.getUser();
        user.setConnectionApproved(false);
        user.setEquipmentStatus(null);
        contracts.delete(contract);

        log.info("User id={} cancelled contract {}", userId, contract.getId());
    }

    private String nextEquipmentId() {
        String candidate;
        do {
            candidate = "EQ" + ThreadLocalRandom.current().nextInt(100_000, 1_000_000);
        } while (contracts.existsByEquipmentId(candidate));
        return candidate;
    }
}
