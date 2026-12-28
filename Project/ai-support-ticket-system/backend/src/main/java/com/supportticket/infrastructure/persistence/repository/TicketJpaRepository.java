package com.supportticket.infrastructure.persistence.repository;

import com.supportticket.domain.ticketing.TicketState;
import com.supportticket.infrastructure.persistence.entity.TicketEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TicketJpaRepository extends JpaRepository<TicketEntity, UUID> {
    List<TicketEntity> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);
    List<TicketEntity> findByAssignedAgentIdOrderByCreatedAtDesc(UUID agentId);
    List<TicketEntity> findByStateOrderByCreatedAtDesc(TicketState state);
    long countByState(TicketState state);
}