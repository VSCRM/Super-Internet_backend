package net.superinternet.backend.repository;

import net.superinternet.backend.dto.ConversationResponse;
import net.superinternet.backend.entity.ChatMessage;
import net.superinternet.backend.entity.SenderRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findByClientIdOrderBySentAtAsc(Long clientId);

    long countByClientIdAndSenderRoleAndReadFalse(Long clientId, SenderRole senderRole);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ChatMessage m set m.read = true
            where m.client.id = :clientId and m.senderRole = :role and m.read = false
            """)
    int markRead(@Param("clientId") Long clientId, @Param("role") SenderRole role);

    // Deletes the whole thread of one client. Flushes pending changes first, then clears the persistence context
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from ChatMessage m where m.client.id = :clientId")
    int deleteThread(@Param("clientId") Long clientId);

    // Latest message per client (highest id = newest, no timestamp ties), newest conversation first
    @Query("""
            select new net.superinternet.backend.dto.ConversationResponse(
                m.client.id, m.client.email, m.client.fio, m.body, m.sentAt, m.senderRole,
                (select count(u) from ChatMessage u
                 where u.client.id = m.client.id
                   and u.senderRole = net.superinternet.backend.entity.SenderRole.CLIENT
                   and u.read = false))
            from ChatMessage m
            where m.id = (select max(l.id) from ChatMessage l where l.client.id = m.client.id)
            order by m.id desc
            """)
    List<ConversationResponse> findConversations();
}
