package net.superinternet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.dto.BalanceResponse;
import net.superinternet.backend.dto.PaymentResponse;
import net.superinternet.backend.dto.TopUpRequest;
import net.superinternet.backend.entity.Payment;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.error.UserNotFoundException;
import net.superinternet.backend.repository.PaymentRepository;
import net.superinternet.backend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

@Log4j2
@Service
@RequiredArgsConstructor
public class PaymentService {
    private final PaymentRepository payments;
    private final UserRepository users;
    private final PaymentGateway gateway;
    private final ContractBiller biller;

    @Transactional
    public PaymentResponse topUp(Long userId, TopUpRequest request) {
        // Row lock: two parallel top-ups of one client are applied one after another, none is lost
        User user = users.findByIdForUpdate(userId).orElseThrow(UserNotFoundException::new);
        BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_UP);

        // The gateway is called first: if it declines, nothing below has changed yet
        GatewayReceipt receipt = gateway.charge(userId, amount);
        return PaymentResponse.from(credit(user, amount, receipt, request.recurring()));
    }

    // The one place where money enters a balance: the Mock top-up and a Privat24 payment confirmed by the bank both
    // end here. The caller holds the row lock of the user and runs inside a transaction
    public Payment credit(User user, BigDecimal amount, GatewayReceipt receipt, Boolean recurring) {
        BigDecimal newBalance = user.getBalance().add(amount);
        user.setBalance(newBalance);
        user.setLastPaymentDate(Instant.now());
        if (recurring != null)
            user.setRecurring(recurring);

        Payment payment = new Payment();
        payment.setUser(user);
        payment.setAmount(amount);
        payment.setBalanceAfter(newBalance);
        payment.setGateway(receipt.gateway());
        payment.setTransactionId(receipt.transactionId());
        payments.save(payment);

        log.info("Payment {} of {} UAH credited to user id={}", receipt.transactionId(), amount, user.getId());
        // If the contract is in debt and the new balance covers the tariff, it is charged and reactivated now
        biller.settleDept(user.getId());
        return payment;
    }

    // Row lock, like in a top-up: a parallel top-up must not overwrite the flag, and the flag must not overwrite
    // a fresh balance
    @Transactional
    public BalanceResponse setRecurring(Long userId, boolean recurring) {
        User user = users.findByIdForUpdate(userId).orElseThrow(UserNotFoundException::new);
        user.setRecurring(recurring);

        log.info("Recurring payment of user id={} set to {}", userId, recurring);
        return BalanceResponse.from(user);
    }

    @Transactional(readOnly = true)
    public BalanceResponse balance(Long userId) {
        return users.findById(userId).map(BalanceResponse::from).orElseThrow(UserNotFoundException::new);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> history(Long userId) {
        if (!users.existsById(userId))
            throw new UserNotFoundException();
        return payments.findAllByUserIdOrderByCreatedAtDesc(userId).stream().map(PaymentResponse::from).toList();
    }
}
