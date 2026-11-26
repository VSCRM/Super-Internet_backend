package net.superinternet.backend.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.superinternet.backend.dto.*;
import net.superinternet.backend.service.PaymentService;
import net.superinternet.backend.service.Privat24Service;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
    private final Privat24Service privat24Service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    public PaymentResponse topUp(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TopUpRequest request) {
        return paymentService.topUp(Long.valueOf(jwt.getSubject()), request);
    }

    // Real payment: answers with the link of the bank's payment page. The balance is credited on the callback below
    @PostMapping("/privat24/checkout")
    @PreAuthorize("hasRole('CLIENT')")
    public CheckoutResponse privat24Checkout(@AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody TopUpRequest request) {
        return privat24Service.checkout(Long.valueOf(jwt.getSubject()), request);
    }

    // Called by the bank, not by a browser: it has no JWT and is protected by the signature of the request
    @PostMapping(path = "/privat24/callback", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public void privat24Callback(@RequestParam String data, @RequestParam String signature) {
        privat24Service.handleCallback(data, signature);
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
