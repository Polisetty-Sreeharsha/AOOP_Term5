package com.supportticket.infrastructure.persistence.entity;

import com.supportticket.domain.ai.AiCallStatus;
import com.supportticket.domain.ticketing.UrgencyLevel;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_suggestions", indexes = {
        @Index(name = "idx_suggestions_ticket", columnList = "ticket_id")
})
public class AISuggestionEntity {

    @Id
    @Column(columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "ticket_id", nullable = false, columnDefinition = "BINARY(16)")
    private UUID ticketId;

    @Column(name = "suggested_category", length = 80)
    private String suggestedCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "suggested_urgency", length = 20)
    private UrgencyLevel suggestedUrgency;

    @Column(name = "draft_reply", columnDefinition = "TEXT")
    private String draftReply;

    @Column(name = "provider_metadata", length = 255)
    private String providerMetadata;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AiCallStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AISuggestionEntity() {}

    public AISuggestionEntity(
            UUID id,
            UUID ticketId,
            String suggestedCategory,
            UrgencyLevel suggestedUrgency,
            String draftReply,
            String providerMetadata,
            AiCallStatus status,
            Instant createdAt
    ) {
        this.id = id;
        this.ticketId = ticketId;
        this.suggestedCategory = suggestedCategory;
        this.suggestedUrgency = suggestedUrgency;
        this.draftReply = draftReply;
        this.providerMetadata = providerMetadata;
        this.status = status;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getTicketId() { return ticketId; }
    public String getSuggestedCategory() { return suggestedCategory; }
    public UrgencyLevel getSuggestedUrgency() { return suggestedUrgency; }
    public String getDraftReply() { return draftReply; }
    public String getProviderMetadata() { return providerMetadata; }
    public AiCallStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}