package com.supportticket.application.service;

import com.supportticket.application.dto.AiDtos.DecisionResponse;
import com.supportticket.application.dto.AiDtos.SubmitDecisionRequest;
import com.supportticket.application.dto.AiDtos.SuggestionResponse;
import com.supportticket.domain.ai.AiCallStatus;
import com.supportticket.domain.ai.DecisionType;
import com.supportticket.domain.conversation.SenderType;
import com.supportticket.domain.identity.Role;
import com.supportticket.domain.ticketing.TicketState;
import com.supportticket.domain.ticketing.UrgencyLevel;
import com.supportticket.infrastructure.ai.AiTriageProvider;
import com.supportticket.infrastructure.ai.AiTriageProvider.TriageResult;
import com.supportticket.infrastructure.persistence.entity.AISuggestionEntity;
import com.supportticket.infrastructure.persistence.entity.AgentDecisionEntity;
import com.supportticket.infrastructure.persistence.entity.ConversationMessageEntity;
import com.supportticket.infrastructure.persistence.entity.TicketEntity;
import com.supportticket.infrastructure.persistence.entity.UserEntity;
import com.supportticket.infrastructure.persistence.repository.AISuggestionJpaRepository;
import com.supportticket.infrastructure.persistence.repository.AgentDecisionJpaRepository;
import com.supportticket.infrastructure.persistence.repository.ConversationMessageJpaRepository;
import com.supportticket.infrastructure.persistence.repository.TicketJpaRepository;
import com.supportticket.infrastructure.security.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiAssistantServiceTest {

    @Mock
    private TicketJpaRepository ticketRepository;

    @Mock
    private AISuggestionJpaRepository suggestionRepository;

    @Mock
    private AgentDecisionJpaRepository decisionRepository;

    @Mock
    private ConversationMessageJpaRepository messageRepository;

    @Mock
    private AiTriageProvider triageProvider;

    @InjectMocks
    private AiAssistantService aiAssistantService;

    private final Instant now = Instant.now();

    private UserEntity makeAgent(String email) {
        return new UserEntity(UUID.randomUUID(), "Agent", email, "hash", Role.AGENT, true);
    }

    private TicketEntity makeTicket(UUID agentId, TicketState state) {
        return new TicketEntity(
                UUID.randomUUID(),
                UUID.randomUUID(),
                agentId,
                "Invoice issue",
                "Charged twice on my bill",
                null,
                null,
                state,
                now,
                now,
                agentId != null ? now : null
        );
    }

    private AISuggestionEntity makeSuggestion(UUID ticketId) {
        return new AISuggestionEntity(
                UUID.randomUUID(),
                ticketId,
                "BILLING",
                UrgencyLevel.HIGH,
                "We are reviewing your invoice.\n\nBest regards,\nSupport Team",
                "gemini-3.5-flash-lite",
                AiCallStatus.SUCCEEDED,
                now
        );
    }

    @Test
    void generateSuggestionSavesSucceededResultForAssignedAgent() {
        UserEntity agent = makeAgent("a@example.com");
        TicketEntity ticket = makeTicket(agent.getId(), TicketState.ASSIGNED);

        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));
        when(triageProvider.analyze(ticket.getSubject(), ticket.getDescription()))
                .thenReturn(new TriageResult("BILLING", UrgencyLevel.HIGH, "Checking invoice.", "gemini-3.5-flash-lite"));
        when(suggestionRepository.save(any(AISuggestionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SuggestionResponse response = aiAssistantService.generateSuggestion(agent, ticket.getId());

        assertEquals(AiCallStatus.SUCCEEDED, response.status());
        assertEquals("BILLING", response.suggestedCategory());
        assertEquals(UrgencyLevel.HIGH, response.suggestedUrgency());
        assertEquals("gemini-3.5-flash-lite", response.providerMetadata());
    }

    @Test
    void generateSuggestionRecordsFailedStatusWhenProviderThrows() {
        UserEntity agent = makeAgent("a@example.com");
        TicketEntity ticket = makeTicket(agent.getId(), TicketState.ASSIGNED);

        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));
        when(triageProvider.analyze(ticket.getSubject(), ticket.getDescription()))
                .thenThrow(new RuntimeException("boom"));
        when(suggestionRepository.save(any(AISuggestionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SuggestionResponse response = aiAssistantService.generateSuggestion(agent, ticket.getId());

        assertEquals(AiCallStatus.FAILED, response.status());
        assertNull(response.suggestedCategory());
        assertEquals("error: boom", response.providerMetadata());
    }

    @Test
    void generateSuggestionBlockedForOtherAgentsTicket() {
        UserEntity agentA = makeAgent("a@example.com");
        UserEntity agentB = makeAgent("b@example.com");
        TicketEntity ticket = makeTicket(agentB.getId(), TicketState.ASSIGNED);

        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

        ApiException ex = assertThrows(ApiException.class,
                () -> aiAssistantService.generateSuggestion(agentA, ticket.getId()));

        assertEquals("You can only access AI triage for tickets assigned to you", ex.getMessage());
        verifyNoInteractions(triageProvider);
    }

    @Test
    void listSuggestionsBlockedForOtherAgentsTicket() {
        UserEntity agentA = makeAgent("a@example.com");
        UserEntity agentB = makeAgent("b@example.com");
        TicketEntity ticket = makeTicket(agentB.getId(), TicketState.ASSIGNED);

        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

        ApiException ex = assertThrows(ApiException.class,
                () -> aiAssistantService.listSuggestions(agentA, ticket.getId()));

        assertEquals("You can only access AI triage for tickets assigned to you", ex.getMessage());
        verifyNoInteractions(suggestionRepository);
    }

    @Test
    void generateSuggestionBlockedForClosedTicket() {
        UserEntity agent = makeAgent("a@example.com");
        TicketEntity closed = makeTicket(agent.getId(), TicketState.CLOSED);

        when(ticketRepository.findById(closed.getId())).thenReturn(Optional.of(closed));

        ApiException ex = assertThrows(ApiException.class,
                () -> aiAssistantService.generateSuggestion(agent, closed.getId()));

        assertEquals("Cannot generate AI suggestions for a closed ticket", ex.getMessage());
        verifyNoInteractions(triageProvider);
    }

    @Test
    void recordDecisionAcceptedUpdatesTicketAndSendsReply() {
        UserEntity agent = makeAgent("a@example.com");
        TicketEntity ticket = makeTicket(agent.getId(), TicketState.ASSIGNED);
        AISuggestionEntity suggestion = makeSuggestion(ticket.getId());

        when(suggestionRepository.findById(suggestion.getId())).thenReturn(Optional.of(suggestion));
        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));
        when(decisionRepository.save(any(AgentDecisionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SubmitDecisionRequest request = new SubmitDecisionRequest(DecisionType.ACCEPTED, null, null, null, true);
        DecisionResponse response = aiAssistantService.recordDecision(agent, suggestion.getId(), request);

        assertEquals(DecisionType.ACCEPTED, response.decisionType());
        assertEquals("BILLING", response.approvedCategory());
        assertEquals(UrgencyLevel.HIGH, response.approvedUrgency());
        assertEquals("BILLING", ticket.getCategory());
        assertEquals(UrgencyLevel.HIGH, ticket.getUrgency());

        verify(ticketRepository).save(ticket);
        ArgumentCaptor<ConversationMessageEntity> msgCaptor = ArgumentCaptor.forClass(ConversationMessageEntity.class);
        verify(messageRepository).save(msgCaptor.capture());
        assertEquals(SenderType.AGENT, msgCaptor.getValue().getSenderType());
        assertEquals(suggestion.getDraftReply(), msgCaptor.getValue().getText());
    }

    @Test
    void recordDecisionEditedAppliesOverridesWithoutSendingReplyWhenFalse() {
        UserEntity agent = makeAgent("a@example.com");
        TicketEntity ticket = makeTicket(agent.getId(), TicketState.ASSIGNED);
        AISuggestionEntity suggestion = makeSuggestion(ticket.getId());

        when(suggestionRepository.findById(suggestion.getId())).thenReturn(Optional.of(suggestion));
        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));
        when(decisionRepository.save(any(AgentDecisionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SubmitDecisionRequest request = new SubmitDecisionRequest(
                DecisionType.EDITED,
                "ACCOUNT_ACCESS",
                UrgencyLevel.CRITICAL,
                "Updated reply text",
                false
        );
        DecisionResponse response = aiAssistantService.recordDecision(agent, suggestion.getId(), request);

        assertEquals(DecisionType.EDITED, response.decisionType());
        assertEquals("ACCOUNT_ACCESS", ticket.getCategory());
        assertEquals(UrgencyLevel.CRITICAL, ticket.getUrgency());
        verify(ticketRepository).save(ticket);
        verify(messageRepository, never()).save(any());
    }

    @Test
    void recordDecisionRejectedLeavesTicketUnchangedAndSendsNoReply() {
        UserEntity agent = makeAgent("a@example.com");
        TicketEntity ticket = makeTicket(agent.getId(), TicketState.ASSIGNED);
        AISuggestionEntity suggestion = makeSuggestion(ticket.getId());

        when(suggestionRepository.findById(suggestion.getId())).thenReturn(Optional.of(suggestion));
        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));
        when(decisionRepository.save(any(AgentDecisionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SubmitDecisionRequest request = new SubmitDecisionRequest(
                DecisionType.REJECTED,
                "BILLING",
                UrgencyLevel.HIGH,
                "Should not be sent",
                true
        );
        DecisionResponse response = aiAssistantService.recordDecision(agent, suggestion.getId(), request);

        assertEquals(DecisionType.REJECTED, response.decisionType());
        assertNull(response.approvedCategory());
        assertNull(response.approvedUrgency());
        assertNull(response.approvedReply());
        assertNull(ticket.getCategory());
        verify(ticketRepository, never()).save(any());
        verify(messageRepository, never()).save(any());
    }

    @Test
    void recordDecisionBlockedForClosedTicket() {
        UserEntity agent = makeAgent("a@example.com");
        TicketEntity closed = makeTicket(agent.getId(), TicketState.CLOSED);
        AISuggestionEntity suggestion = makeSuggestion(closed.getId());

        when(suggestionRepository.findById(suggestion.getId())).thenReturn(Optional.of(suggestion));
        when(ticketRepository.findById(closed.getId())).thenReturn(Optional.of(closed));

        SubmitDecisionRequest request = new SubmitDecisionRequest(DecisionType.ACCEPTED, null, null, null, false);
        ApiException ex = assertThrows(ApiException.class,
                () -> aiAssistantService.recordDecision(agent, suggestion.getId(), request));

        assertEquals("Cannot record AI decisions for a closed ticket", ex.getMessage());
        verify(decisionRepository, never()).save(any());
    }
}