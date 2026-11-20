package net.superinternet.backend.dto;

import net.superinternet.backend.entity.SenderRole;

import java.time.Instant;

// One row per client thread: who, the last message, and how many client messages are still unread by staff
public record ConversationResponse(Long clientId, String clientEmail, String clientFio, String lastMessage,
                                   Instant lastMessageAt, SenderRole lastSenderRole, Long unreadFromClient) {}
