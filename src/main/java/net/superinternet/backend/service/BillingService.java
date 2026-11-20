package net.superinternet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.dto.BillingSummary;
import net.superinternet.backend.dto.ChargeResponse;
import net.superinternet.backend.entity.Contract;
import net.superinternet.backend.entity.ContractStatus;
import net.superinternet.backend.repository.ChargeRepository;
import net.superinternet.backend.repository.ContractRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Log4j2
@Service
@RequiredArgsConstructor
public class BillingService {
    private final ContractRepository contracts;
    private final ChargeRepository charges;
    private final ContractBiller biller;

    // Not transactional on purpose: every contract is billed in its own transaction inside ContractBiller.
    // Safe to run any number of times: a contract is charged at most once per period.
    public BillingSummary run(LocalDate period) {
        int charged = 0;
        int debt = 0;
        int skipped = 0;
        int failed = 0;

        for (Contract contract : contracts.findAllByStatusIn(List.of(ContractStatus.ACTIVE, ContractStatus.DEBT))) {
            try {
                switch (biller.bill(contract.getId(), period)) {
                    case CHARGED -> charged++;
                    case DEBT -> debt++;
                    default -> skipped++;
                }
            } catch (RuntimeException e) {
                failed++;
                log.error("Billing failed for contract {}", contract.getId(), e);
            }
        }
        log.info("Billing for {} finished: charged={} debt={} skipped={} failed={}", period, charged, debt, skipped,
                failed);
        return new BillingSummary(period, charged, debt, skipped, failed);
    }

    // Daily run also catches up after downtime and retries contracts that are in debt
    @Scheduled(cron = "0 0 3 * * *", zone = "UTC")
    public void runDaily() {
        run(ContractBiller.currentPeriod());
    }

    @Transactional(readOnly = true)
    public List<ChargeResponse> history(Long userId) {
        return charges.findAllByUserIdOrderByPeriodDesc(userId).stream().map(ChargeResponse::from).toList();
    }
}
