package com.supportticket.domain.conversation;

import java.time.Instant;
import java.util.Objects;

import com.supportticket.domain.identity.UserId;
import com.supportticket.domain.ticketing.TicketId;

public final class ConversationMessage {
    private final MessageId id;
    private final TicketId ticketId;
    private final UserId senderId;
    private final SenderType senderType;
    private final String text;
    private final Instant createdAt;

    public ConversationMessage(
            MessageId id,
            TicketId ticketId,
            UserId senderId,
            SenderType senderType,
            String text,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "Message ID cannot be null");
        this.ticketId = Objects.requireNonNull(ticketId, "Ticket ID cannot be null");
        this.senderId = Objects.requireNonNull(senderId, "Sender ID cannot be null");
        this.senderType = Objects.requireNonNull(senderType, "Sender type cannot be null");
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Message text cannot be blank");
        }
        this.text = text.trim();
        this.createdAt = Objects.requireNonNull(createdAt, "Created timestamp cannot be null");
    }

    public MessageId getId() { return id; }
    public TicketId getTicketId() { return ticketId; }
    public UserId getSenderId() { return senderId; }
    public SenderType getSenderType() { return senderType; }
    public String getText() { return text; }
    public Instant getCreatedAt() { return createdAt; }
}