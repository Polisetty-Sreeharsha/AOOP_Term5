package com.supportticket.domain.ticketing;

import java.util.EnumSet;
import java.util.Set;

public enum TicketState {
    OPEN,
    ASSIGNED,
    IN_PROGRESS,
    WAITING_FOR_CUSTOMER,
    RESOLVED,
    CLOSED;

    public Set<TicketState> allowedTransitions() {
        return switch (this) {
            case OPEN -> EnumSet.of(ASSIGNED, IN_PROGRESS, CLOSED);
            case ASSIGNED -> EnumSet.of(IN_PROGRESS, WAITING_FOR_CUSTOMER, RESOLVED, CLOSED);
            case IN_PROGRESS -> EnumSet.of(WAITING_FOR_CUSTOMER, RESOLVED, CLOSED);
            case WAITING_FOR_CUSTOMER -> EnumSet.of(IN_PROGRESS, RESOLVED, CLOSED);
            case RESOLVED -> EnumSet.of(CLOSED, IN_PROGRESS); // explicit reopen if issue persists
            case CLOSED -> EnumSet.noneOf(TicketState.class);  // terminal state
        };
    }

    public boolean canTransitionTo(TicketState next) {
        return next != null && allowedTransitions().contains(next);
    }

    public boolean allowsReply() {
        return this != CLOSED;
    }
}