package net.superinternet.backend.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.superinternet.backend.dto.ConversationResponse;
import net.superinternet.backend.dto.MessageResponse;
import net.superinternet.backend.dto.SendMessageRequest;
import net.superinternet.backend.service.ChatService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {
    private final ChatService chatService;

    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    public MessageResponse send(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SendMessageRequest request) {
        return chatService.sendAsClient(Long.valueOf(jwt.getSubject()), request);
    }

    @GetMapping("/messages")
    @PreAuthorize("hasRole('CLIENT')")
    public List<MessageResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return chatService.readAsClient(Long.valueOf(jwt.getSubject()));
    }

    @PostMapping("/clients/{clientId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPPORT','ADMIN')")
    public MessageResponse reply(@AuthenticationPrincipal Jwt jwt, @PathVariable Long clientId,
                                 @Valid @RequestBody SendMessageRequest request) {
        return chatService.sendAsStaff(Long.valueOf(jwt.getSubject()), clientId, request);
    }

    @GetMapping("/clients/{clientId}/messages")
    @PreAuthorize("hasAnyRole('SUPPORT','ADMIN')")
    public List<MessageResponse> thread(@PathVariable Long clientId) {
        return chatService.readAsStaff(clientId);
    }

    @DeleteMapping("/clients/{clientId}/messages")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('SUPPORT','ADMIN')")
    public void close(@PathVariable Long clientId) {
        chatService.close(clientId);
    }

    @GetMapping("/conversations")
    @PreAuthorize("hasAnyRole('SUPPORT','ADMIN')")
    public List<ConversationResponse> conversations() {
        return chatService.conversations();
    }
}
