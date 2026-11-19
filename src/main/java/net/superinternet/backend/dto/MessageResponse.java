package net.superinternet.backend.dto;

import net.superinternet.backend.entity.ChatMessage;
import net.superinternet.backend.entity.SenderRole;

import java.time.Instant;

public record MessageResponse(Long id, Long clientId, SenderRole senderRole, Long senderId, String body, Instant sentAt,
                              boolean read) {
    public static MessageResponse from(ChatMessage m) {
        Long senderId = m.getSender() == null ? null : m.getSender().getId();
        return new MessageResponse(m.getId(), m.getClient().getId(), m.getSenderRole(), senderId, m.getBody(),
                m.getSentAt(), m.isRead());
    }
}
