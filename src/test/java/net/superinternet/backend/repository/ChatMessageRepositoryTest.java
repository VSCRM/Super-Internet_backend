package net.superinternet.backend.repository;

import jakarta.transaction.Transactional;
import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.ChatMessage;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.SenderRole;
import net.superinternet.backend.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
public class ChatMessageRepositoryTest {
    @Autowired
    private UserRepository users;
    @Autowired
    private ChatMessageRepository messages;

    private User savedClient(String email) {
        User user = new User();
        user.setEmail(email);
        user.setRole(Role.CLIENT);
        return users.saveAndFlush(user);
    }

    private void addMessage(User client, SenderRole role, String body, Instant sentAt) {
        ChatMessage message = new ChatMessage();
        message.setClient(client);
        message.setSenderRole(role);
        message.setBody(body);
        message.setSentAt(sentAt);
        messages.saveAndFlush(message);
    }

    @Test
    void returnsThreadInChronologicalOrder() {
        User client = savedClient("chat1@gmail.com");
        Instant now = Instant.now();
        addMessage(client, SenderRole.SUPPORT, "second", now.plusSeconds(10));
        addMessage(client, SenderRole.CLIENT, "first", now);

        List<ChatMessage> thread = messages.findByClientIdOrderBySentAtAsc(client.getId());

        assertThat(thread).extracting(ChatMessage::getBody).containsExactly("first", "second");
    }

    @Test
    void marksClientMessagesAsReadWithoutTouchingOtherThreads() {
        User first = savedClient("chat2@gmail.com");
        User second = savedClient("chat3@gmail.com");
        addMessage(first, SenderRole.CLIENT, "hello", Instant.now());
        addMessage(second, SenderRole.CLIENT, "other thread", Instant.now());

        int updated = messages.markRead(first.getId(), SenderRole.CLIENT);

        assertThat(updated).isEqualTo(1);
        assertThat(messages.countByClientIdAndSenderRoleAndReadFalse(first.getId(), SenderRole.CLIENT)).isZero();
        assertThat(messages.countByClientIdAndSenderRoleAndReadFalse(second.getId(), SenderRole.CLIENT)).isEqualTo(1);
    }
}
