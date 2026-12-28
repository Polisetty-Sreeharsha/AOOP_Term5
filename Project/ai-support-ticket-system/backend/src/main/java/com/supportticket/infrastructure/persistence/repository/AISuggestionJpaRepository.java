package com.supportticket.infrastructure.persistence.repository;

import com.supportticket.infrastructure.persistence.entity.AISuggestionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AISuggestionJpaRepository extends JpaRepository<AISuggestionEntity, UUID> {
    List<AISuggestionEntity> findByTicketIdOrderByCreatedAtDesc(UUID ticketId);
}