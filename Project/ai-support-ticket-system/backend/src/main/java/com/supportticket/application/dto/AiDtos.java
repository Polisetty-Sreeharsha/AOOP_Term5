package com.supportticket.application.dto;

import com.supportticket.domain.ai.AiCallStatus;
import com.supportticket.domain.ai.DecisionType;
import com.supportticket.domain.ticketing.UrgencyLevel;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AiDtos {
    private AiDtos() {}

    public record SubmitDecisionRequest(
            @NotNull DecisionType decisionType,
            String approvedCategory,
            UrgencyLevel approvedUrgency,
            String approvedReply,
            Boolean sendReply
    ) {}

    public record DecisionResponse(
            UUID id,
            UUID suggestionId,
            UUID agentId,
            DecisionType decisionType,
            String approvedCategory,
            UrgencyLevel approvedUrgency,
            String approvedReply,
            Instant decidedAt
    ) {}

    public record SuggestionResponse(
            UUID id,
            UUID ticketId,
            String suggestedCategory,
            UrgencyLevel suggestedUrgency,
            String draftReply,
            String providerMetadata,
            AiCallStatus status,
            Instant createdAt,
            List<DecisionResponse> decisions
    ) {}
}