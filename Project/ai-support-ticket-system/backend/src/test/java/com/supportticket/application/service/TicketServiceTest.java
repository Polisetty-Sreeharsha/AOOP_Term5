package com.supportticket.application.service;

import com.supportticket.application.dto.TicketDtos.SendMessageRequest;
import com.supportticket.application.dto.TicketDtos.SupervisorMetricsResponse;
import com.supportticket.application.dto.TicketDtos.TicketResponse;
import com.supportticket.domain.identity.Role;
import com.supportticket.domain.ticketing.TicketState;
import com.supportticket.domain.ticketing.UrgencyLevel;
import com.supportticket.infrastructure.persistence.entity.TicketEntity;
import com.supportticket.infrastructure.persistence.entity.UserEntity;
import com.supportticket.infrastructure.persistence.repository.ConversationMessageJpaRepository;
import com.supportticket.infrastructure.persistence.repository.TicketJpaRepository;
import com.supportticket.infrastructure.persistence.repository.UserJpaRepository;
import com.supportticket.infrastructure.security.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    @Mock
    private TicketJpaRepository ticketRepository;

    @Mock
    private ConversationMessageJpaRepository messageRepository;

    @Mock
    private UserJpaRepository userRepository;

    @InjectMocks
    private TicketService ticketService;

    private final Instant now = Instant.now();

    private UserEntity makeUser(Role role, boolean active, String email) {
        return new UserEntity(UUID.randomUUID(), "Test " + role.name(), email, "hash", role, active);
    }

    private TicketEntity makeTicket(UUID customerId, UUID agentId, TicketState state, Instant createdAt) {
        return new TicketEntity(
                UUID.randomUUID(),
                customerId,
                agentId,
                "Sample subject",
                "Sample description",
                null,
                null,
                state,
                createdAt,
                createdAt,
                agentId != null ? createdAt : null
        );
    }

    @Test
    void agentOnlySeesTicketsAssignedToThem() {
        UserEntity customer = makeUser(Role.CUSTOMER, true, "cust@example.com");
        UserEntity agentA = makeUser(Role.AGENT, true, "a@example.com");
        UserEntity agentB = makeUser(Role.AGENT, true, "b@example.com");

        TicketEntity assignedToA = makeTicket(customer.getId(), agentA.getId(), TicketState.ASSIGNED, now);
        TicketEntity assignedToB = makeTicket(customer.getId(), agentB.getId(), TicketState.ASSIGNED, now);
        TicketEntity unassigned = makeTicket(customer.getId(), null, TicketState.OPEN, now);

        when(ticketRepository.findAll()).thenReturn(List.of(assignedToA, assignedToB, unassigned));

        List<TicketResponse> result = ticketService.listPermittedTickets(agentA);

        assertEquals(1, result.size());
        assertEquals(assignedToA.getId(), result.get(0).id());
    }

    @Test
    void customerOnlySeesOwnTickets() {
        UserEntity customer = makeUser(Role.CUSTOMER, true, "cust@example.com");
        TicketEntity ownTicket = makeTicket(customer.getId(), null, TicketState.OPEN, now);

        when(ticketRepository.findByCustomerIdOrderByCreatedAtDesc(customer.getId()))
                .thenReturn(List.of(ownTicket));

        List<TicketResponse> result = ticketService.listPermittedTickets(customer);

        assertEquals(1, result.size());
        assertEquals(ownTicket.getId(), result.get(0).id());
        verify(ticketRepository, never()).findAll();
    }

    @Test
    void supervisorSeesAllTicketsNewestFirst() {
        UserEntity customer = makeUser(Role.CUSTOMER, true, "cust@example.com");
        UserEntity supervisor = makeUser(Role.SUPERVISOR, true, "sup@example.com");

        TicketEntity older = makeTicket(customer.getId(), null, TicketState.OPEN, now.minus(Duration.ofHours(5)));
        TicketEntity newer = makeTicket(customer.getId(), null, TicketState.OPEN, now);

        when(ticketRepository.findAll()).thenReturn(List.of(older, newer));

        List<TicketResponse> result = ticketService.listPermittedTickets(supervisor);

        assertEquals(2, result.size());
        assertEquals(newer.getId(), result.get(0).id());
        assertEquals(older.getId(), result.get(1).id());
    }

    @Test
    void agentCannotReadUnassignedOrOtherAgentsTicket() {
        UserEntity customer = makeUser(Role.CUSTOMER, true, "cust@example.com");
        UserEntity agentA = makeUser(Role.AGENT, true, "a@example.com");
        UserEntity agentB = makeUser(Role.AGENT, true, "b@example.com");

        TicketEntity unassigned = makeTicket(customer.getId(), null, TicketState.OPEN, now);
        TicketEntity otherAgentTicket = makeTicket(customer.getId(), agentB.getId(), TicketState.ASSIGNED, now);

        when(ticketRepository.findById(unassigned.getId())).thenReturn(Optional.of(unassigned));
        when(ticketRepository.findById(otherAgentTicket.getId())).thenReturn(Optional.of(otherAgentTicket));

        ApiException ex1 = assertThrows(ApiException.class,
                () -> ticketService.getTicketDetail(agentA, unassigned.getId()));
        ApiException ex2 = assertThrows(ApiException.class,
                () -> ticketService.getTicketDetail(agentA, otherAgentTicket.getId()));

        assertEquals("You can only access tickets assigned to you", ex1.getMessage());
        assertEquals("You can only access tickets assigned to you", ex2.getMessage());
    }

    @Test
    void customerCannotReadAnotherCustomersTicket() {
        UserEntity customerA = makeUser(Role.CUSTOMER, true, "ca@example.com");
        UserEntity customerB = makeUser(Role.CUSTOMER, true, "cb@example.com");
        TicketEntity otherTicket = makeTicket(customerB.getId(), null, TicketState.OPEN, now);

        when(ticketRepository.findById(otherTicket.getId())).thenReturn(Optional.of(otherTicket));

        ApiException ex = assertThrows(ApiException.class,
                () -> ticketService.getTicketDetail(customerA, otherTicket.getId()));

        assertEquals("You can only access your own tickets", ex.getMessage());
    }

    @Test
    void assignTicketMovesOpenTicketToAssignedAndSetsAgent() {
        UserEntity customer = makeUser(Role.CUSTOMER, true, "cust@example.com");
        UserEntity supervisor = makeUser(Role.SUPERVISOR, true, "sup@example.com");
        UserEntity agent = makeUser(Role.AGENT, true, "a@example.com");
        TicketEntity ticket = makeTicket(customer.getId(), null, TicketState.OPEN, now);

        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));
        when(userRepository.findById(agent.getId())).thenReturn(Optional.of(agent));
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        TicketResponse result = ticketService.assignTicket(supervisor, ticket.getId(), agent.getId());

        assertEquals(TicketState.ASSIGNED, result.state());
        assertEquals(agent.getId(), result.assignedAgentId());
        assertNotNull(result.assignedAt());
    }

    @Test
    void assignTicketRejectsInactiveAgent() {
        UserEntity customer = makeUser(Role.CUSTOMER, true, "cust@example.com");
        UserEntity supervisor = makeUser(Role.SUPERVISOR, true, "sup@example.com");
        UserEntity inactiveAgent = makeUser(Role.AGENT, false, "old@example.com");
        TicketEntity ticket = makeTicket(customer.getId(), null, TicketState.OPEN, now);

        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));
        when(userRepository.findById(inactiveAgent.getId())).thenReturn(Optional.of(inactiveAgent));

        ApiException ex = assertThrows(ApiException.class,
                () -> ticketService.assignTicket(supervisor, ticket.getId(), inactiveAgent.getId()));

        assertEquals("Target user must be an active AGENT", ex.getMessage());
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void assignTicketRejectsClosedTicket() {
        UserEntity customer = makeUser(Role.CUSTOMER, true, "cust@example.com");
        UserEntity supervisor = makeUser(Role.SUPERVISOR, true, "sup@example.com");
        UserEntity agent = makeUser(Role.AGENT, true, "a@example.com");
        TicketEntity closed = makeTicket(customer.getId(), null, TicketState.CLOSED, now);

        when(ticketRepository.findById(closed.getId())).thenReturn(Optional.of(closed));

        ApiException ex = assertThrows(ApiException.class,
                () -> ticketService.assignTicket(supervisor, closed.getId(), agent.getId()));

        assertEquals("Cannot assign a closed ticket", ex.getMessage());
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void updateStatusBlocksManualTransitionToAssigned() {
        UserEntity customer = makeUser(Role.CUSTOMER, true, "cust@example.com");
        UserEntity supervisor = makeUser(Role.SUPERVISOR, true, "sup@example.com");
        TicketEntity open = makeTicket(customer.getId(), null, TicketState.OPEN, now);

        when(ticketRepository.findById(open.getId())).thenReturn(Optional.of(open));

        ApiException ex = assertThrows(ApiException.class,
                () -> ticketService.updateStatus(supervisor, open.getId(), TicketState.ASSIGNED));

        assertEquals("Use agent assignment to move a ticket to ASSIGNED", ex.getMessage());
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void addMessageRejectsClosedTicket() {
        UserEntity customer = makeUser(Role.CUSTOMER, true, "cust@example.com");
        UserEntity agent = makeUser(Role.AGENT, true, "a@example.com");
        TicketEntity closed = makeTicket(customer.getId(), agent.getId(), TicketState.CLOSED, now);

        when(ticketRepository.findById(closed.getId())).thenReturn(Optional.of(closed));

        ApiException ex = assertThrows(ApiException.class,
                () -> ticketService.addMessage(agent, closed.getId(), new SendMessageRequest("Follow-up")));

        assertEquals("Closed tickets cannot accept replies", ex.getMessage());
        verify(messageRepository, never()).save(any());
    }

    @Test
    void updateStatusRejectsTransitionFromClosed() {
        UserEntity customer = makeUser(Role.CUSTOMER, true, "cust@example.com");
        UserEntity supervisor = makeUser(Role.SUPERVISOR, true, "sup@example.com");
        TicketEntity closed = makeTicket(customer.getId(), null, TicketState.CLOSED, now);

        when(ticketRepository.findById(closed.getId())).thenReturn(Optional.of(closed));

        ApiException ex = assertThrows(ApiException.class,
                () -> ticketService.updateStatus(supervisor, closed.getId(), TicketState.IN_PROGRESS));

        assertEquals("Invalid state transition from CLOSED to IN_PROGRESS", ex.getMessage());
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void supervisorMetricsGroupsAgeingBucketsAndExcludesClosedFromWorkload() {
        UserEntity customer = makeUser(Role.CUSTOMER, true, "cust@example.com");
        UserEntity agent = makeUser(Role.AGENT, true, "a@example.com");

        TicketEntity fresh = makeTicket(customer.getId(), agent.getId(), TicketState.ASSIGNED, now.minus(Duration.ofHours(2)));
        TicketEntity mid = makeTicket(customer.getId(), agent.getId(), TicketState.IN_PROGRESS, now.minus(Duration.ofHours(48)));
        TicketEntity stale = makeTicket(customer.getId(), null, TicketState.OPEN, now.minus(Duration.ofHours(100)));
        TicketEntity closed = makeTicket(customer.getId(), agent.getId(), TicketState.CLOSED, now.minus(Duration.ofHours(120)));

        when(ticketRepository.findAll()).thenReturn(List.of(fresh, mid, stale, closed));
        when(userRepository.findByRoleAndActiveTrue(Role.AGENT)).thenReturn(List.of(agent));

        SupervisorMetricsResponse metrics = ticketService.getSupervisorMetrics();

        assertEquals(4, metrics.totalTickets());
        assertEquals(1L, metrics.ageingBuckets().get("under_24h"));
        assertEquals(1L, metrics.ageingBuckets().get("1_to_3_days"));
        assertEquals(1L, metrics.ageingBuckets().get("over_3_days"));
        assertEquals(1L, metrics.countByState().get("CLOSED"));
        assertEquals(1, metrics.agentWorkload().size());
        assertEquals(2L, metrics.agentWorkload().get(0).openAssignedCount());
    }
}