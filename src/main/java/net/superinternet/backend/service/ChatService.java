package net.superinternet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.superinternet.backend.dto.ConversationResponse;
import net.superinternet.backend.dto.MessageResponse;
import net.superinternet.backend.dto.SendMessageRequest;
import net.superinternet.backend.entity.ChatMessage;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.SenderRole;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.error.UserNotFoundException;
import net.superinternet.backend.repository.ChatMessageRepository;
import net.superinternet.backend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Log4j2
@Service
@RequiredArgsConstructor
public class ChatService {
    private final ChatMessageRepository messages;
    private final UserRepository users;

    @Transactional
    public MessageResponse sendAsClient(Long clientId, SendMessageRequest request) {
        User client = users.findById(clientId).orElseThrow(UserNotFoundException::new);
        return save(client, SenderRole.CLIENT, client, request.body());
    }

    @Transactional
    public MessageResponse sendAsStaff(Long staffId, Long clientId, SendMessageRequest request) {
        // Row lock: parallel replies to one client do not lose unread counter increments
        User client =
                users.findByIdForUpdate(clientId).filter(u -> u.getRole()==Role.CLIENT).orElseThrow(UserNotFoundException::new);
        client.setUnreadMessages(client.getUnreadMessages() + 1);
        return save(client, SenderRole.SUPPORT, users.getReferenceById(staffId), request.body());
    }

    @Transactional
    public List<MessageResponse> readAsClient(Long clientId) {
        User client = users.findByIdForUpdate(clientId).orElseThrow(UserNotFoundException::new);
        client.setUnreadMessages(0);
        return thread(clientId, SenderRole.SUPPORT);
    }

    @Transactional
    public List<MessageResponse> readAsStaff(Long clientId) {
        users.findById(clientId).filter(u -> u.getRole()==Role.CLIENT).orElseThrow(UserNotFoundException::new);
        return thread(clientId, SenderRole.CLIENT);
    }

    // Marks the other side's messages as read, then returns the whole thread.
    // markRead flushes pending changes first and then clears the persistence context,
    // so no managed entity may be touched after this call
    private List<MessageResponse> thread(Long clientId, SenderRole incoming) {
        messages.markRead(clientId, incoming);
        return messages.findByClientIdOrderBySentAtAsc(clientId).stream().map(MessageResponse::from).toList();
    }

    // Closing a ticket deletes the client's whole thread and resets the unread counter, so the conversation
    // disappears from the staff list. The client can start a new thread by writing again
    @Transactional
    public void close(Long clientId) {
        // Row lock: a parallel staff reply cannot raise the counter after it was reset
        User client = users.findByIdForUpdate(clientId).filter(u -> u.getRole()==Role.CLIENT).orElseThrow(UserNotFoundException::new);
        client.setUnreadMessages(0);

        // Flushes the counter first, then clears the persistence context: no managed entity may be touched after this
        int removed = messages.deleteThread(clientId);
        log.info("Ticket of client id={} closed, {} messages deleted", clientId, removed);
    }

    @Transactional(readOnly = true)
    public List<ConversationResponse> conversations() {
        return messages.findConversations();
    }

    private MessageResponse save(User client, SenderRole role, User sender, String body) {
        ChatMessage message = new ChatMessage();
        message.setClient(client);
        message.setSenderRole(role);
        message.setSender(sender);
        message.setBody(body.trim());
        messages.save(message);

        log.info("Chat message id={} from {} in thread of client id={}", message.getId(), role, client.getId());
        return MessageResponse.from(message);
    }
}
