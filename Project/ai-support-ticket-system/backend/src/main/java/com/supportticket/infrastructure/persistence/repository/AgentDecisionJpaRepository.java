package com.supportticket.infrastructure.persistence.repository;

import com.supportticket.infrastructure.persistence.entity.AgentDecisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AgentDecisionJpaRepository extends JpaRepository<AgentDecisionEntity, UUID> {
    List<AgentDecisionEntity> findBySuggestionIdOrderByDecidedAtDesc(UUID suggestionId);
}