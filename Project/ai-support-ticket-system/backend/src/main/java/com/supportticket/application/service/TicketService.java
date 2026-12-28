package com.supportticket.application.service;

import com.supportticket.application.dto.AuthDtos.UserResponse;
import com.supportticket.application.dto.TicketDtos.*;
import com.supportticket.domain.conversation.SenderType;
import com.supportticket.domain.identity.Role;
import com.supportticket.domain.ticketing.TicketState;
import com.supportticket.infrastructure.persistence.entity.ConversationMessageEntity;
import com.supportticket.infrastructure.persistence.entity.TicketEntity;
import com.supportticket.infrastructure.persistence.entity.UserEntity;
import com.supportticket.infrastructure.persistence.repository.ConversationMessageJpaRepository;
import com.supportticket.infrastructure.persistence.repository.TicketJpaRepository;
import com.supportticket.infrastructure.persistence.repository.UserJpaRepository;
import com.supportticket.infrastructure.security.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class TicketService {
    private final TicketJpaRepository ticketRepository;
    private final ConversationMessageJpaRepository messageRepository;
    private final UserJpaRepository userRepository;

    public TicketService(
            TicketJpaRepository ticketRepository,
            ConversationMessageJpaRepository messageRepository,
            UserJpaRepository userRepository
    ) {
        this.ticketRepository = ticketRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public TicketResponse createTicket(UserEntity customer, CreateTicketRequest request) {
        Instant now = Instant.now();
        TicketEntity entity = new TicketEntity(
                UUID.randomUUID(),
                customer.getId(),
                null,
                request.subject().trim(),
                request.description().trim(),
                null,
                null,
                TicketState.OPEN,
                now,
                now,
                null
        );
        return toTicketResponse(ticketRepository.save(entity));
    }

    public List<TicketResponse> listPermittedTickets(UserEntity user) {
        List<TicketEntity> entities = switch (user.getRole()) {
            case CUSTOMER -> ticketRepository.findByCustomerIdOrderByCreatedAtDesc(user.getId());
            case AGENT -> ticketRepository.findAll()
                    .stream()
                    .filter(t -> user.getId().equals(t.getAssignedAgentId()))
                    .sorted(Comparator.comparing(TicketEntity::getCreatedAt).reversed())
                    .toList();
            case SUPERVISOR -> ticketRepository.findAll()
                    .stream()
                    .sorted(Comparator.comparing(TicketEntity::getCreatedAt).reversed())
                    .toList();
        };
        return entities.stream().map(this::toTicketResponse).toList();
    }

    public TicketDetailResponse getTicketDetail(UserEntity user, UUID ticketId) {
        TicketEntity ticket = findTicketOrThrow(ticketId);
        enforceTicketReadAccess(user, ticket);
        List<MessageResponse> messages = messageRepository.findByTicketIdOrderByCreatedAtAsc(ticketId)
                .stream()
                .map(this::toMessageResponse)
                .toList();
        return new TicketDetailResponse(toTicketResponse(ticket), messages);
    }

    @Transactional
    public TicketResponse assignTicket(UserEntity caller, UUID ticketId, UUID agentId) {
        TicketEntity ticket = findTicketOrThrow(ticketId);
        if (ticket.getState() == TicketState.CLOSED) {
            throw new ApiException(HttpStatus.CONFLICT, "Cannot assign a closed ticket");
        }
        UserEntity agent = userRepository.findById(agentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Agent not found"));
        if (agent.getRole() != Role.AGENT || !agent.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Target user must be an active AGENT");
        }
        Instant now = Instant.now();
        ticket.setAssignedAgentId(agent.getId());
        ticket.setAssignedAt(now);
        ticket.setUpdatedAt(now);
        if (ticket.getState() == TicketState.OPEN) {
            ticket.setState(TicketState.ASSIGNED);
        }
        return toTicketResponse(ticketRepository.save(ticket));
    }

    @Transactional
    public MessageResponse addMessage(UserEntity sender, UUID ticketId, SendMessageRequest request) {
        TicketEntity ticket = findTicketOrThrow(ticketId);
        enforceTicketReadAccess(sender, ticket);
        if (!ticket.getState().allowsReply()) {
            throw new ApiException(HttpStatus.CONFLICT, "Closed tickets cannot accept replies");
        }
        SenderType senderType = sender.getRole() == Role.CUSTOMER ? SenderType.CUSTOMER : SenderType.AGENT;
        Instant now = Instant.now();
        ConversationMessageEntity msg = new ConversationMessageEntity(
                UUID.randomUUID(),
                ticketId,
                sender.getId(),
                senderType,
                request.text().trim(),
                now
        );
        ticket.setUpdatedAt(now);
        ticketRepository.save(ticket);
        return toMessageResponse(messageRepository.save(msg));
    }

    @Transactional
    public TicketResponse updateStatus(UserEntity caller, UUID ticketId, TicketState nextState) {
        TicketEntity ticket = findTicketOrThrow(ticketId);
        enforceTicketReadAccess(caller, ticket);
        if (nextState == TicketState.ASSIGNED) {
            throw new ApiException(HttpStatus.CONFLICT, "Use agent assignment to move a ticket to ASSIGNED");
        }
        if (!ticket.getState().canTransitionTo(nextState)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Invalid state transition from " + ticket.getState() + " to " + nextState
            );
        }
        ticket.setState(nextState);
        ticket.setUpdatedAt(Instant.now());
        return toTicketResponse(ticketRepository.save(ticket));
    }

    public List<UserResponse> listActiveAgents() {
        return userRepository.findByRoleAndActiveTrue(Role.AGENT)
                .stream()
                .map(AuthService::toUserResponse)
                .toList();
    }

    public SupervisorMetricsResponse getSupervisorMetrics() {
        List<TicketEntity> allTickets = ticketRepository.findAll();
        Map<String, Long> countByState = new LinkedHashMap<>();
        for (TicketState s : TicketState.values()) {
            countByState.put(s.name(), 0L);
        }
        Map<String, Long> ageingBuckets = new LinkedHashMap<>();
        ageingBuckets.put("under_24h", 0L);
        ageingBuckets.put("1_to_3_days", 0L);
        ageingBuckets.put("over_3_days", 0L);

        Map<UUID, Long> assignedOpenCounts = new HashMap<>();
        Instant now = Instant.now();

        for (TicketEntity t : allTickets) {
            countByState.merge(t.getState().name(), 1L, Long::sum);
            boolean isUnresolved = t.getState() != TicketState.RESOLVED && t.getState() != TicketState.CLOSED;
            if (isUnresolved) {
                long hours = Duration.between(t.getCreatedAt(), now).toHours();
                if (hours < 24) {
                    ageingBuckets.merge("under_24h", 1L, Long::sum);
                } else if (hours <= 72) {
                    ageingBuckets.merge("1_to_3_days", 1L, Long::sum);
                } else {
                    ageingBuckets.merge("over_3_days", 1L, Long::sum);
                }
                if (t.getAssignedAgentId() != null) {
                    assignedOpenCounts.merge(t.getAssignedAgentId(), 1L, Long::sum);
                }
            }
        }

        List<AgentWorkloadItem> workload = userRepository.findByRoleAndActiveTrue(Role.AGENT)
                .stream()
                .map(a -> new AgentWorkloadItem(
                        a.getId(),
                        a.getFullName(),
                        assignedOpenCounts.getOrDefault(a.getId(), 0L)
                ))
                .toList();

        return new SupervisorMetricsResponse(allTickets.size(), countByState, ageingBuckets, workload);
    }

    private TicketEntity findTicketOrThrow(UUID ticketId) {
        return ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ticket not found"));
    }

    private void enforceTicketReadAccess(UserEntity user, TicketEntity ticket) {
        if (user.getRole() == Role.CUSTOMER && !ticket.getCustomerId().equals(user.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only access your own tickets");
        }
        if (user.getRole() == Role.AGENT && !user.getId().equals(ticket.getAssignedAgentId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only access tickets assigned to you");
        }
    }

    private TicketResponse toTicketResponse(TicketEntity t) {
        return new TicketResponse(
                t.getId(), t.getCustomerId(), t.getAssignedAgentId(),
                t.getSubject(), t.getDescription(), t.getCategory(),
                t.getUrgency(), t.getState(), t.getCreatedAt(),
                t.getUpdatedAt(), t.getAssignedAt(), t.getVersion()
        );
    }

    private MessageResponse toMessageResponse(ConversationMessageEntity m) {
        return new MessageResponse(
                m.getId(), m.getTicketId(), m.getSenderId(),
                m.getSenderType(), m.getText(), m.getCreatedAt()
        );
    }
}