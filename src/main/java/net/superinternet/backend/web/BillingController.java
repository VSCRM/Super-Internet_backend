package net.superinternet.backend.web;

import lombok.RequiredArgsConstructor;
import net.superinternet.backend.dto.BillingSummary;
import net.superinternet.backend.dto.ChargeResponse;
import net.superinternet.backend.service.BillingService;
import net.superinternet.backend.service.ContractBiller;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/billing")
@RequiredArgsConstructor
public class BillingController {
    private final BillingService billingService;

    @PostMapping("/run")
    @PreAuthorize("hasRole('ADMIN')")
    public BillingSummary run() {
        return billingService.run(ContractBiller.currentPeriod());
    }

    @GetMapping("/charges")
    @PreAuthorize("hasRole('CLIENT')")
    public List<ChargeResponse> charges(@AuthenticationPrincipal Jwt jwt) {
        return billingService.history(Long.valueOf(jwt.getSubject()));
    }
}
