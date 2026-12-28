package com.supportticket.application.dto;

import com.supportticket.domain.ai.DecisionType;
import com.supportticket.domain.ticketing.UrgencyLevel;

import java.time.Instant;
import java.util.UUID;

public final class AuditDtos {
    private AuditDtos() {}

    public record AuditDecisionItem(
            UUID decisionId,
            UUID suggestionId,
            UUID ticketId,
            String ticketSubject,
            UUID agentId,
            String agentName,
            String agentEmail,
            DecisionType decisionType,
            String suggestedCategory,
            UrgencyLevel suggestedUrgency,
            String approvedCategory,
            UrgencyLevel approvedUrgency,
            String approvedReply,
            String providerMetadata,
            Instant decidedAt
    ) {}
}