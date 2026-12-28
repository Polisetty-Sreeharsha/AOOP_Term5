package com.supportticket.domain.ticketing;

import java.util.Objects;
import java.util.UUID;

public record TicketId(UUID value) {
    public TicketId {
        Objects.requireNonNull(value, "TicketId cannot be null");
    }

    public static TicketId generate() {
        return new TicketId(UUID.randomUUID());
    }

    public static TicketId of(String raw) {
        return new TicketId(UUID.fromString(raw));
    }
}