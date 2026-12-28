package com.supportticket.domain.ai;

import java.time.Instant;
import java.util.Objects;

import com.supportticket.domain.identity.UserId;
import com.supportticket.domain.ticketing.UrgencyLevel;

public final class AgentDecision {
    private final DecisionId id;
    private final SuggestionId suggestionId;
    private final UserId agentId;
    private final DecisionType decisionType;
    private final String approvedCategory;
    private final UrgencyLevel approvedUrgency;
    private final String approvedReply;
    private final Instant decidedAt;

    public AgentDecision(
            DecisionId id,
            SuggestionId suggestionId,
            UserId agentId,
            DecisionType decisionType,
            String approvedCategory,
            UrgencyLevel approvedUrgency,
            String approvedReply,
            Instant decidedAt
    ) {
        this.id = Objects.requireNonNull(id, "Decision ID cannot be null");
        this.suggestionId = Objects.requireNonNull(suggestionId, "Suggestion ID cannot be null");
        this.agentId = Objects.requireNonNull(agentId, "Agent ID cannot be null");
        this.decisionType = Objects.requireNonNull(decisionType, "Decision type cannot be null");
        this.approvedCategory = approvedCategory;
        this.approvedUrgency = approvedUrgency;
        this.approvedReply = approvedReply;
        this.decidedAt = Objects.requireNonNull(decidedAt, "Decided timestamp cannot be null");
    }

    public DecisionId getId() { return id; }
    public SuggestionId getSuggestionId() { return suggestionId; }
    public UserId getAgentId() { return agentId; }
    public DecisionType getDecisionType() { return decisionType; }
    public String getApprovedCategory() { return approvedCategory; }
    public UrgencyLevel getApprovedUrgency() { return approvedUrgency; }
    public String getApprovedReply() { return approvedReply; }
    public Instant getDecidedAt() { return decidedAt; }
}