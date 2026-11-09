package net.superinternet.backend.repository;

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
}
