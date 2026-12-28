package com.supportticket.infrastructure.persistence.entity;

import com.supportticket.domain.ai.DecisionType;
import com.supportticket.domain.ticketing.UrgencyLevel;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "agent_decisions", indexes = {
        @Index(name = "idx_decisions_suggestion", columnList = "suggestion_id")
})
public class AgentDecisionEntity {

    @Id
    @Column(columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "suggestion_id", nullable = false, columnDefinition = "BINARY(16)")
    private UUID suggestionId;

    @Column(name = "agent_id", nullable = false, columnDefinition = "BINARY(16)")
    private UUID agentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_type", nullable = false, length = 20)
    private DecisionType decisionType;

    @Column(name = "approved_category", length = 80)
    private String approvedCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "approved_urgency", length = 20)
    private UrgencyLevel approvedUrgency;

    @Column(name = "approved_reply", columnDefinition = "TEXT")
    private String approvedReply;

    @Column(name = "decided_at", nullable = false)
    private Instant decidedAt;

    protected AgentDecisionEntity() {}

    public AgentDecisionEntity(
            UUID id,
            UUID suggestionId,
            UUID agentId,
            DecisionType decisionType,
            String approvedCategory,
            UrgencyLevel approvedUrgency,
            String approvedReply,
            Instant decidedAt
    ) {
        this.id = id;
        this.suggestionId = suggestionId;
        this.agentId = agentId;
        this.decisionType = decisionType;
        this.approvedCategory = approvedCategory;
        this.approvedUrgency = approvedUrgency;
        this.approvedReply = approvedReply;
        this.decidedAt = decidedAt;
    }

    public UUID getId() { return id; }
    public UUID getSuggestionId() { return suggestionId; }
    public UUID getAgentId() { return agentId; }
    public DecisionType getDecisionType() { return decisionType; }
    public String getApprovedCategory() { return approvedCategory; }
    public UrgencyLevel getApprovedUrgency() { return approvedUrgency; }
    public String getApprovedReply() { return approvedReply; }
    public Instant getDecidedAt() { return decidedAt; }
}