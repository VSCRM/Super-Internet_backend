package net.superinternet.backend.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.superinternet.backend.dto.AuthResponse;
import net.superinternet.backend.dto.RegisterRequest;
import net.superinternet.backend.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }
}
