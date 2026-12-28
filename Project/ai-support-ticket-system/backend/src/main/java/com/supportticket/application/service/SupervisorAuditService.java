package com.supportticket.application.service;

import com.supportticket.application.dto.AuditDtos.AuditDecisionItem;
import com.supportticket.domain.ai.DecisionType;
import com.supportticket.infrastructure.persistence.entity.AISuggestionEntity;
import com.supportticket.infrastructure.persistence.entity.AgentDecisionEntity;
import com.supportticket.infrastructure.persistence.entity.TicketEntity;
import com.supportticket.infrastructure.persistence.entity.UserEntity;
import com.supportticket.infrastructure.persistence.repository.AISuggestionJpaRepository;
import com.supportticket.infrastructure.persistence.repository.AgentDecisionJpaRepository;
import com.supportticket.infrastructure.persistence.repository.TicketJpaRepository;
import com.supportticket.infrastructure.persistence.repository.UserJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SupervisorAuditService {
    private final AgentDecisionJpaRepository decisionRepository;
    private final AISuggestionJpaRepository suggestionRepository;
    private final TicketJpaRepository ticketRepository;
    private final UserJpaRepository userRepository;

    public SupervisorAuditService(
            AgentDecisionJpaRepository decisionRepository,
            AISuggestionJpaRepository suggestionRepository,
            TicketJpaRepository ticketRepository,
            UserJpaRepository userRepository
    ) {
        this.decisionRepository = decisionRepository;
        this.suggestionRepository = suggestionRepository;
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<AuditDecisionItem> listAuditDecisions(DecisionType decisionType) {
        List<AgentDecisionEntity> decisions = decisionRepository.findAll().stream()
                .filter(d -> decisionType == null || d.getDecisionType() == decisionType)
                .sorted(Comparator.comparing(AgentDecisionEntity::getDecidedAt).reversed())
                .toList();

        if (decisions.isEmpty()) {
            return List.of();
        }

        Set<UUID> suggestionIds = decisions.stream()
                .map(AgentDecisionEntity::getSuggestionId)
                .collect(Collectors.toSet());
        Map<UUID, AISuggestionEntity> suggestionsById = suggestionRepository.findAllById(suggestionIds).stream()
                .collect(Collectors.toMap(AISuggestionEntity::getId, Function.identity()));

        Set<UUID> ticketIds = suggestionsById.values().stream()
                .map(AISuggestionEntity::getTicketId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, TicketEntity> ticketsById = ticketRepository.findAllById(ticketIds).stream()
                .collect(Collectors.toMap(TicketEntity::getId, Function.identity()));

        Set<UUID> agentIds = decisions.stream()
                .map(AgentDecisionEntity::getAgentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, UserEntity> usersById = userRepository.findAllById(agentIds).stream()
                .collect(Collectors.toMap(UserEntity::getId, Function.identity()));

        return decisions.stream().map(d -> {
            AISuggestionEntity suggestion = suggestionsById.get(d.getSuggestionId());
            TicketEntity ticket = suggestion != null ? ticketsById.get(suggestion.getTicketId()) : null;
            UserEntity agent = usersById.get(d.getAgentId());

            return new AuditDecisionItem(
                    d.getId(),
                    d.getSuggestionId(),
                    ticket != null ? ticket.getId() : (suggestion != null ? suggestion.getTicketId() : null),
                    ticket != null ? ticket.getSubject() : "Unknown ticket",
                    d.getAgentId(),
                    agent != null ? agent.getFullName() : "Unknown user",
                    agent != null ? agent.getEmail() : "",
                    d.getDecisionType(),
                    suggestion != null ? suggestion.getSuggestedCategory() : null,
                    suggestion != null ? suggestion.getSuggestedUrgency() : null,
                    d.getApprovedCategory(),
                    d.getApprovedUrgency(),
                    d.getApprovedReply(),
                    suggestion != null ? suggestion.getProviderMetadata() : null,
                    d.getDecidedAt()
            );
        }).toList();
    }
}