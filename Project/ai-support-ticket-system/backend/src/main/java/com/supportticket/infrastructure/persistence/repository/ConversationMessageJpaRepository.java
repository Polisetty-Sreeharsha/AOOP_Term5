package com.supportticket.infrastructure.persistence.repository;

import com.supportticket.infrastructure.persistence.entity.ConversationMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ConversationMessageJpaRepository extends JpaRepository<ConversationMessageEntity, UUID> {
    List<ConversationMessageEntity> findByTicketIdOrderByCreatedAtAsc(UUID ticketId);
}