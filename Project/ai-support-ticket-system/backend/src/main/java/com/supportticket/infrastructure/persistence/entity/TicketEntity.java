package com.supportticket.infrastructure.persistence.entity;

import com.supportticket.domain.ticketing.TicketState;
import com.supportticket.domain.ticketing.UrgencyLevel;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tickets", indexes = {
        @Index(name = "idx_tickets_customer", columnList = "customer_id"),
        @Index(name = "idx_tickets_agent", columnList = "assigned_agent_id"),
        @Index(name = "idx_tickets_state", columnList = "state"),
        @Index(name = "idx_tickets_created_at", columnList = "created_at")
})
public class TicketEntity {

    @Id
    @Column(columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "customer_id", nullable = false, columnDefinition = "BINARY(16)")
    private UUID customerId;

    @Column(name = "assigned_agent_id", columnDefinition = "BINARY(16)")
    private UUID assignedAgentId;

    @Column(nullable = false, length = 200)
    private String subject;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(length = 80)
    private String category;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private UrgencyLevel urgency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TicketState state;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "assigned_at")
    private Instant assignedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected TicketEntity() {}

    public TicketEntity(
            UUID id,
            UUID customerId,
            UUID assignedAgentId,
            String subject,
            String description,
            String category,
            UrgencyLevel urgency,
            TicketState state,
            Instant createdAt,
            Instant updatedAt,
            Instant assignedAt
    ) {
        this.id = id;
        this.customerId = customerId;
        this.assignedAgentId = assignedAgentId;
        this.subject = subject;
        this.description = description;
        this.category = category;
        this.urgency = urgency;
        this.state = state;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.assignedAt = assignedAt;
    }

    public UUID getId() { return id; }
    public UUID getCustomerId() { return customerId; }
    public UUID getAssignedAgentId() { return assignedAgentId; }
    public String getSubject() { return subject; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public UrgencyLevel getUrgency() { return urgency; }
    public TicketState getState() { return state; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getAssignedAt() { return assignedAt; }
    public Long getVersion() { return version; }

    public void setAssignedAgentId(UUID assignedAgentId) { this.assignedAgentId = assignedAgentId; }
    public void setCategory(String category) { this.category = category; }
    public void setUrgency(UrgencyLevel urgency) { this.urgency = urgency; }
    public void setState(TicketState state) { this.state = state; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public void setAssignedAt(Instant assignedAt) { this.assignedAt = assignedAt; }
}