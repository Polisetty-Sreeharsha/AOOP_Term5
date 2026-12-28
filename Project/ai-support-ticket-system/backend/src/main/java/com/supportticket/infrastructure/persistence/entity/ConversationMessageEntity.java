package com.supportticket.infrastructure.persistence.entity;

import com.supportticket.domain.conversation.SenderType;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "conversation_messages", indexes = {
        @Index(name = "idx_messages_ticket", columnList = "ticket_id, created_at")
})
public class ConversationMessageEntity {

    @Id
    @Column(columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "ticket_id", nullable = false, columnDefinition = "BINARY(16)")
    private UUID ticketId;

    @Column(name = "sender_id", nullable = false, columnDefinition = "BINARY(16)")
    private UUID senderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "sender_type", nullable = false, length = 20)
    private SenderType senderType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String text;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ConversationMessageEntity() {}

    public ConversationMessageEntity(UUID id, UUID ticketId, UUID senderId, SenderType senderType, String text, Instant createdAt) {
        this.id = id;
        this.ticketId = ticketId;
        this.senderId = senderId;
        this.senderType = senderType;
        this.text = text;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getTicketId() { return ticketId; }
    public UUID getSenderId() { return senderId; }
    public SenderType getSenderType() { return senderType; }
    public String getText() { return text; }
    public Instant getCreatedAt() { return createdAt; }
}