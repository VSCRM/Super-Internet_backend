package net.superinternet.backend.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.superinternet.backend.dto.ContractResponse;
import net.superinternet.backend.dto.CreateContractRequest;
import net.superinternet.backend.dto.UpdateAddressRequest;
import net.superinternet.backend.dto.UpdateContractRequest;
import net.superinternet.backend.entity.ContractStatus;
import net.superinternet.backend.service.ContractService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/contracts")
@RequiredArgsConstructor
public class ContractController {
    private final ContractService contractService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    public ContractResponse create(@AuthenticationPrincipal Jwt jwt,
                                   @Valid @RequestBody CreateContractRequest request) {
        return contractService.create(Long.valueOf(jwt.getSubject()), request);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public ContractResponse mine(@AuthenticationPrincipal Jwt jwt) {
        return contractService.getOwn(Long.valueOf(jwt.getSubject()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPPORT','ADMIN')")
    public List<ContractResponse> list(@RequestParam(required = false) ContractStatus status) {
        return contractService.list(status);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('SUPPORT','ADMIN')")
    public ContractResponse approve(@PathVariable UUID id) {
        return contractService.approve(id);
    }

    @PatchMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public ContractResponse updateOwnAddress(@AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody UpdateAddressRequest request) {
        return contractService.updateOwnAddress(Long.valueOf(jwt.getSubject()), request);
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CLIENT')")
    public void cancelOwn(@AuthenticationPrincipal Jwt jwt) {
        contractService.cancelOwn(Long.valueOf(jwt.getSubject()));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPPORT','ADMIN')")
    public ContractResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateContractRequest request) {
        return contractService.update(id, request);
    }
}
