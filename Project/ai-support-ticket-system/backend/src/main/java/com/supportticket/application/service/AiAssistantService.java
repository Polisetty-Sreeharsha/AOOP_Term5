package com.supportticket.application.service;

import com.supportticket.application.dto.AiDtos.DecisionResponse;
import com.supportticket.application.dto.AiDtos.SubmitDecisionRequest;
import com.supportticket.application.dto.AiDtos.SuggestionResponse;
import com.supportticket.domain.ai.AiCallStatus;
import com.supportticket.domain.ai.DecisionType;
import com.supportticket.domain.conversation.SenderType;
import com.supportticket.domain.identity.Role;
import com.supportticket.domain.ticketing.TicketState;
import com.supportticket.infrastructure.ai.AiTriageProvider;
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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AiAssistantService {
    private final TicketJpaRepository ticketRepository;
    private final AISuggestionJpaRepository suggestionRepository;
    private final AgentDecisionJpaRepository decisionRepository;
    private final ConversationMessageJpaRepository messageRepository;
    private final AiTriageProvider triageProvider;

    public AiAssistantService(
            TicketJpaRepository ticketRepository,
            AISuggestionJpaRepository suggestionRepository,
            AgentDecisionJpaRepository decisionRepository,
            ConversationMessageJpaRepository messageRepository,
            AiTriageProvider triageProvider
    ) {
        this.ticketRepository = ticketRepository;
        this.suggestionRepository = suggestionRepository;
        this.decisionRepository = decisionRepository;
        this.messageRepository = messageRepository;
        this.triageProvider = triageProvider;
    }

    @Transactional
    public SuggestionResponse generateSuggestion(UserEntity caller, UUID ticketId) {
        TicketEntity ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ticket not found"));

        enforceAgentTicketAccess(caller, ticket);

        if (ticket.getState() == TicketState.CLOSED) {
            throw new ApiException(HttpStatus.CONFLICT, "Cannot generate AI suggestions for a closed ticket");
        }

        Instant now = Instant.now();
        AISuggestionEntity entity;
        try {
            AiTriageProvider.TriageResult result = triageProvider.analyze(ticket.getSubject(), ticket.getDescription());
            entity = new AISuggestionEntity(
                    UUID.randomUUID(),
                    ticket.getId(),
                    result.category(),
                    result.urgency(),
                    result.draftReply(),
                    result.providerMetadata(),
                    AiCallStatus.SUCCEEDED,
                    now
            );
        } catch (Exception ex) {
            entity = new AISuggestionEntity(
                    UUID.randomUUID(),
                    ticket.getId(),
                    null,
                    null,
                    null,
                    "error: " + ex.getMessage(),
                    AiCallStatus.FAILED,
                    now
            );
        }
        AISuggestionEntity saved = suggestionRepository.save(entity);
        return toSuggestionResponse(saved);
    }

    public List<SuggestionResponse> listSuggestions(UserEntity caller, UUID ticketId) {
        TicketEntity ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ticket not found"));
        enforceAgentTicketAccess(caller, ticket);
        return suggestionRepository.findByTicketIdOrderByCreatedAtDesc(ticketId)
                .stream()
                .map(this::toSuggestionResponse)
                .toList();
    }

    @Transactional
    public DecisionResponse recordDecision(UserEntity agent, UUID suggestionId, SubmitDecisionRequest request) {
        AISuggestionEntity suggestion = suggestionRepository.findById(suggestionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "AI suggestion not found"));

        TicketEntity ticket = ticketRepository.findById(suggestion.getTicketId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ticket not found"));

        enforceAgentTicketAccess(agent, ticket);

        if (ticket.getState() == TicketState.CLOSED) {
            throw new ApiException(HttpStatus.CONFLICT, "Cannot record AI decisions for a closed ticket");
        }

        DecisionType type = request.decisionType();
        String finalCategory = type == DecisionType.REJECTED
                ? null
                : (request.approvedCategory() != null && !request.approvedCategory().isBlank()
                        ? request.approvedCategory().trim()
                        : suggestion.getSuggestedCategory());
        var finalUrgency = type == DecisionType.REJECTED
                ? null
                : (request.approvedUrgency() != null
                        ? request.approvedUrgency()
                        : suggestion.getSuggestedUrgency());
        String finalReply = type == DecisionType.REJECTED
                ? null
                : (request.approvedReply() != null && !request.approvedReply().isBlank()
                        ? request.approvedReply().trim()
                        : suggestion.getDraftReply());

        Instant now = Instant.now();
        AgentDecisionEntity decision = decisionRepository.save(new AgentDecisionEntity(
                UUID.randomUUID(),
                suggestion.getId(),
                agent.getId(),
                type,
                finalCategory,
                finalUrgency,
                finalReply,
                now
        ));

        if (type == DecisionType.ACCEPTED || type == DecisionType.EDITED) {
            if (finalCategory != null) {
                ticket.setCategory(finalCategory);
            }
            if (finalUrgency != null) {
                ticket.setUrgency(finalUrgency);
            }
            ticket.setUpdatedAt(now);
            ticketRepository.save(ticket);

            boolean shouldSendReply = Boolean.TRUE.equals(request.sendReply());
            if (shouldSendReply && finalReply != null && !finalReply.isBlank()) {
                messageRepository.save(new ConversationMessageEntity(
                        UUID.randomUUID(),
                        ticket.getId(),
                        agent.getId(),
                        SenderType.AGENT,
                        finalReply,
                        now
                ));
            }
        }

        return toDecisionResponse(decision);
    }

    private void enforceAgentTicketAccess(UserEntity caller, TicketEntity ticket) {
        if (caller.getRole() == Role.AGENT && !caller.getId().equals(ticket.getAssignedAgentId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only access AI triage for tickets assigned to you");
        }
    }

    private SuggestionResponse toSuggestionResponse(AISuggestionEntity s) {
        List<DecisionResponse> decisions = decisionRepository
                .findBySuggestionIdOrderByDecidedAtDesc(s.getId())
                .stream()
                .map(this::toDecisionResponse)
                .toList();

        return new SuggestionResponse(
                s.getId(),
                s.getTicketId(),
                s.getSuggestedCategory(),
                s.getSuggestedUrgency(),
                s.getDraftReply(),
                s.getProviderMetadata(),
                s.getStatus(),
                s.getCreatedAt(),
                decisions
        );
    }

    private DecisionResponse toDecisionResponse(AgentDecisionEntity d) {
        return new DecisionResponse(
                d.getId(),
                d.getSuggestionId(),
                d.getAgentId(),
                d.getDecisionType(),
                d.getApprovedCategory(),
                d.getApprovedUrgency(),
                d.getApprovedReply(),
                d.getDecidedAt()
        );
    }
}