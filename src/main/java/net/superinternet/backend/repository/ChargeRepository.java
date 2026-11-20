package net.superinternet.backend.repository;

import net.superinternet.backend.entity.Charge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ChargeRepository extends JpaRepository<Charge, UUID> {
    boolean existsByContractIdAndPeriod(UUID contractId, LocalDate period);

    List<Charge> findAllByUserIdOrderByPeriodDesc(Long userId);
}
