package com.supportticket.domain.ticketing;

import com.supportticket.domain.identity.Agent;
import com.supportticket.domain.identity.UserId;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class TicketTest {

    private final Instant now = Instant.parse("2026-12-27T17:00:00Z");

    @Test
    void createNewTicketStartsOpen() {
        UserId customerId = UserId.generate();
        Ticket ticket = Ticket.createNew(customerId, "Payment pending", "Amount deducted", now);

        assertNotNull(ticket.getId());
        assertEquals(customerId, ticket.getCustomerId());
        assertEquals(TicketState.OPEN, ticket.getState());
        assertTrue(ticket.allowsReply());
    }

    @Test
    void createNewTicketRejectsBlankSubject() {
        assertThrows(IllegalArgumentException.class, () ->
                Ticket.createNew(UserId.generate(), "   ", "Valid description", now)
        );
    }

    @Test
    void assignToActiveAgentMovesOpenTicketToAssigned() {
        Ticket ticket = Ticket.createNew(UserId.generate(), "Order issue", "Still pending", now);
        Agent agent = new Agent(UserId.generate(), "Priya Rao", "priya@example.com", true);

        ticket.assignTo(agent, now);

        assertEquals(agent.getId(), ticket.getAssignedAgentId());
        assertEquals(TicketState.ASSIGNED, ticket.getState());
    }

    @Test
    void assignToInactiveAgentThrows() {
        Ticket ticket = Ticket.createNew(UserId.generate(), "Order issue", "Still pending", now);
        Agent inactive = new Agent(UserId.generate(), "Inactive Agent", "old@example.com", false);

        assertThrows(IllegalStateException.class, () -> ticket.assignTo(inactive, now));
    }

    @Test
    void closedTicketRejectsTransitionsAndReplies() {
        Ticket ticket = Ticket.createNew(UserId.generate(), "Refund check", "Need update", now);
        ticket.transitionTo(TicketState.CLOSED, now);

        assertFalse(ticket.allowsReply());
        assertThrows(IllegalStateException.class, () ->
                ticket.transitionTo(TicketState.IN_PROGRESS, now)
        );
    }
}