package com.supportticket.domain.ticketing;

import java.time.Instant;
import java.util.Objects;

import com.supportticket.domain.identity.Agent;
import com.supportticket.domain.identity.UserId;

public class Ticket {
    private final TicketId id;
    private final UserId customerId;
    private UserId assignedAgentId;
    private final String subject;
    private final String description;
    private String category;
    private UrgencyLevel urgency;
    private TicketState state;
    private final Instant createdAt;
    private Instant updatedAt;
    private Instant assignedAt;
    private long version;

    private Ticket(
            TicketId id,
            UserId customerId,
            String subject,
            String description,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "Ticket ID cannot be null");
        this.customerId = Objects.requireNonNull(customerId, "Customer ID cannot be null");
        this.subject = requireNonBlank(subject, "Ticket subject cannot be blank");
        this.description = requireNonBlank(description, "Ticket description cannot be blank");
        this.state = TicketState.OPEN;
        this.createdAt = Objects.requireNonNull(createdAt, "Created timestamp cannot be null");
        this.updatedAt = createdAt;
        this.version = 0L;
    }

    public static Ticket createNew(UserId customerId, String subject, String description, Instant now) {
        return new Ticket(TicketId.generate(), customerId, subject, description, now);
    }

    public void assignTo(Agent agent, Instant now) {
        Objects.requireNonNull(agent, "Agent cannot be null");
        Objects.requireNonNull(now, "Timestamp cannot be null");
        if (!agent.isActive()) {
            throw new IllegalStateException("Cannot assign ticket to an inactive agent");
        }
        if (this.state == TicketState.CLOSED) {
            throw new IllegalStateException("Cannot assign a closed ticket");
        }

        this.assignedAgentId = agent.getId();
        this.assignedAt = now;
        this.updatedAt = now;
        if (this.state == TicketState.OPEN) {
            transitionTo(TicketState.ASSIGNED, now);
        }
    }

    public void classify(String category, UrgencyLevel urgency, Instant now) {
        Objects.requireNonNull(now, "Timestamp cannot be null");
        this.category = requireNonBlank(category, "Category cannot be blank");
        this.urgency = Objects.requireNonNull(urgency, "Urgency level cannot be null");
        this.updatedAt = now;
    }

    public void transitionTo(TicketState nextState, Instant now) {
        Objects.requireNonNull(nextState, "Next state cannot be null");
        Objects.requireNonNull(now, "Timestamp cannot be null");
        if (!this.state.canTransitionTo(nextState)) {
            throw new IllegalStateException(
                    "Invalid state transition from " + this.state + " to " + nextState
            );
        }
        this.state = nextState;
        this.updatedAt = now;
    }

    public boolean allowsReply() {
        return this.state.allowsReply();
    }

    public TicketId getId() { return id; }
    public UserId getCustomerId() { return customerId; }
    public UserId getAssignedAgentId() { return assignedAgentId; }
    public String getSubject() { return subject; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public UrgencyLevel getUrgency() { return urgency; }
    public TicketState getState() { return state; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getAssignedAt() { return assignedAt; }
    public long getVersion() { return version; }

    private static String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }
}