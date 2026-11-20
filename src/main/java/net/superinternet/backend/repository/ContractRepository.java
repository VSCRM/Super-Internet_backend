package net.superinternet.backend.repository;

import net.superinternet.backend.entity.Contract;
import net.superinternet.backend.entity.ContractStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ContractRepository extends JpaRepository<Contract, UUID> {
    Optional<Contract> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    boolean existsByEquipmentId(String equipmentId);

    List<Contract> findAllByOrderByCreatedAtDesc();

    List<Contract> findAllByStatusOrderByCreatedAtDesc(ContractStatus status);

    List<Contract> findAllByStatusIn(Collection<ContractStatus> statuses);
}
