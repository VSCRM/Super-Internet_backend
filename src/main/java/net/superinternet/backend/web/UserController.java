package net.superinternet.backend.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.superinternet.backend.dto.EquipmentStatusRequest;
import net.superinternet.backend.dto.SetPasswordRequest;
import net.superinternet.backend.dto.UpdateProfileRequest;
import net.superinternet.backend.dto.UserResponse;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPPORT','ADMIN')")
    public List<UserResponse> list(@RequestParam(required = false) Role role) {
        return userService.list(role);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPPORT','ADMIN')")
    public UserResponse get(@PathVariable Long id) {
        return userService.get(id);
    }

    @PatchMapping("/{id}/equipment-status")
    @PreAuthorize("hasAnyRole('SUPPORT','ADMIN')")
    public UserResponse updateEquipmentStatus(@PathVariable Long id,
                                              @Valid @RequestBody EquipmentStatusRequest request) {
        return userService.updateEquipmentStatus(id, request.equipmentStatus());
    }

    @PatchMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public UserResponse updateMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(Long.valueOf(jwt.getSubject()), request);
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("isAuthenticated()")
    public void setPassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SetPasswordRequest request) {
        userService.setPassword(Long.valueOf(jwt.getSubject()), request);
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CLIENT')")
    public void deleteMe(@AuthenticationPrincipal Jwt jwt) {
        userService.delete(Long.valueOf(jwt.getSubject()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable Long id) {
        userService.delete(id);
    }
}
