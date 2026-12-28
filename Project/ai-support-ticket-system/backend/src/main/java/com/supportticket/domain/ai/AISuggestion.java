package com.supportticket.domain.ai;

import java.time.Instant;
import java.util.Objects;

import com.supportticket.domain.ticketing.TicketId;
import com.supportticket.domain.ticketing.UrgencyLevel;

public final class AISuggestion {
    private final SuggestionId id;
    private final TicketId ticketId;
    private final String suggestedCategory;
    private final UrgencyLevel suggestedUrgency;
    private final String draftReply;
    private final String providerMetadata;
    private final AiCallStatus status;
    private final Instant createdAt;

    public AISuggestion(
            SuggestionId id,
            TicketId ticketId,
            String suggestedCategory,
            UrgencyLevel suggestedUrgency,
            String draftReply,
            String providerMetadata,
            AiCallStatus status,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "Suggestion ID cannot be null");
        this.ticketId = Objects.requireNonNull(ticketId, "Ticket ID cannot be null");
        this.suggestedCategory = suggestedCategory;
        this.suggestedUrgency = suggestedUrgency;
        this.draftReply = draftReply;
        this.providerMetadata = providerMetadata;
        this.status = Objects.requireNonNull(status, "AI call status cannot be null");
        this.createdAt = Objects.requireNonNull(createdAt, "Created timestamp cannot be null");
    }

    public SuggestionId getId() { return id; }
    public TicketId getTicketId() { return ticketId; }
    public String getSuggestedCategory() { return suggestedCategory; }
    public UrgencyLevel getSuggestedUrgency() { return suggestedUrgency; }
    public String getDraftReply() { return draftReply; }
    public String getProviderMetadata() { return providerMetadata; }
    public AiCallStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}