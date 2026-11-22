package net.superinternet.backend.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.superinternet.backend.dto.AuthResponse;
import net.superinternet.backend.dto.RecoveryRequest;
import net.superinternet.backend.dto.ResetPasswordRequest;
import net.superinternet.backend.dto.VerifyCodeRequest;
import net.superinternet.backend.service.PasswordRecoveryService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/password-recovery")
@RequiredArgsConstructor
public class PasswordRecoveryController {
    private final PasswordRecoveryService recoveryService;

    @PostMapping("/request")
    public void request(@Valid @RequestBody RecoveryRequest request) {
        recoveryService.request(request.email());
    }

    @PostMapping("/verify")
    public void verify(@Valid @RequestBody VerifyCodeRequest request) {
        recoveryService.verify(request.email(), request.code());
    }

    @PostMapping("/reset")
    public AuthResponse reset(@Valid @RequestBody ResetPasswordRequest request) {
        return recoveryService.reset(request);
    }
}
