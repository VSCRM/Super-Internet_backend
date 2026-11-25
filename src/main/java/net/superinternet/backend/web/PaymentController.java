package net.superinternet.backend.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.superinternet.backend.dto.BalanceResponse;
import net.superinternet.backend.dto.PaymentResponse;
import net.superinternet.backend.dto.RecurringRequest;
import net.superinternet.backend.dto.TopUpRequest;
import net.superinternet.backend.service.PaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {
    private final PaymentService paymentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    public PaymentResponse topUp(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TopUpRequest request) {
        return paymentService.topUp(Long.valueOf(jwt.getSubject()), request);
    }

    @PatchMapping("/recurring")
    @PreAuthorize("hasRole('CLIENT')")
    public BalanceResponse setRecurring(@AuthenticationPrincipal Jwt jwt,
                                        @Valid @RequestBody RecurringRequest request) {
        return paymentService.setRecurring(Long.valueOf(jwt.getSubject()), request.recurring());
    }

    @GetMapping("/balance")
    @PreAuthorize("hasRole('CLIENT')")
    public BalanceResponse balance(@AuthenticationPrincipal Jwt jwt) {
        return paymentService.balance(Long.valueOf(jwt.getSubject()));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public List<PaymentResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return paymentService.history(Long.valueOf(jwt.getSubject()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPPORT','ADMIN')")
    public List<PaymentResponse> ofClient(@RequestParam Long userId) {
        return paymentService.history(userId);
    }
}
