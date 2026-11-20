package net.superinternet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.entity.Charge;
import net.superinternet.backend.entity.Contract;
import net.superinternet.backend.entity.ContractStatus;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.error.ContractNotFoundException;
import net.superinternet.backend.error.UserNotFoundException;
import net.superinternet.backend.repository.ChargeRepository;
import net.superinternet.backend.repository.ContractRepository;
import net.superinternet.backend.repository.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

// Bills ONE contract for ONE month in its own transaction, so one failure never blocks the others.
// When called from a top-up it joins that transaction, so the payment and the debt repayment are atomic.
@Log4j2
@Component
@RequiredArgsConstructor
public class ContractBiller {
    private final ContractRepository contracts;
    private final ChargeRepository charges;
    private final UserRepository users;
    private final Tariffs tariffs;

    public static LocalDate currentPeriod() {
        return LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1);
    }

    @Transactional
    public BillingOutcome bill(UUID contractId, LocalDate period) {
        Contract contract = contracts.findById(contractId).orElseThrow(ContractNotFoundException::new);
        if (contract.getStatus() == ContractStatus.PENDING)
            return BillingOutcome.SKIPPED;

        // Row lock on the user: a parallel run or top-up waits and then sees the fresh state
        User user = users.findByIdForUpdate(contract.getUser().getId()).orElseThrow(UserNotFoundException::new);
        if (charges.existsByContractIdAndPeriod(contractId, period))
            return BillingOutcome.ALREADY_BILLED;

        BigDecimal price = tariffs.priceOf(contract.getServiceType());
        if (user.getBalance().compareTo(price) < 0) {
            contract.setStatus(ContractStatus.DEBT);
            log.warn("Contract {} moved to DEBT: balance {} is below the price {}", contractId, user.getBalance(),
                    price);
            return BillingOutcome.DEBT;
        }

        BigDecimal newBalance = user.getBalance().subtract(price);
        user.setBalance(newBalance);

        Charge charge = new Charge();
        charge.setContract(contract);
        charge.setUser(user);
        charge.setPeriod(period);
        charge.setAmount(price);
        charge.setBalanceAfter(newBalance);
        charges.save(charge);

        contract.setStatus(ContractStatus.ACTIVE);
        log.info("Contract {} charged {} UAH for {}", contractId, price, period);
        return BillingOutcome.CHARGED;
    }

    @Transactional
    public void settleDept(Long userId) {
        contracts.findByUserId(userId).filter(c -> c.getStatus() == ContractStatus.DEBT).ifPresent(c -> bill(c.getId(), currentPeriod()));
    }
}
