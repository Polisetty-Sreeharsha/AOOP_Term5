package com.supportticket.application.dto;

import com.supportticket.domain.conversation.SenderType;
import com.supportticket.domain.ticketing.TicketState;
import com.supportticket.domain.ticketing.UrgencyLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TicketDtos {
    private TicketDtos() {}

    public record CreateTicketRequest(
            @NotBlank @Size(max = 200) String subject,
            @NotBlank String description
    ) {}

    public record AssignTicketRequest(
            @NotNull UUID agentId
    ) {}

    public record SendMessageRequest(
            @NotBlank String text
    ) {}

    public record UpdateStatusRequest(
            @NotNull TicketState nextState
    ) {}

    public record MessageResponse(
            UUID id,
            UUID ticketId,
            UUID senderId,
            SenderType senderType,
            String text,
            Instant createdAt
    ) {}

    public record TicketResponse(
            UUID id,
            UUID customerId,
            UUID assignedAgentId,
            String subject,
            String description,
            String category,
            UrgencyLevel urgency,
            TicketState state,
            Instant createdAt,
            Instant updatedAt,
            Instant assignedAt,
            Long version
    ) {}

    public record TicketDetailResponse(
            TicketResponse ticket,
            List<MessageResponse> messages
    ) {}

    public record AgentWorkloadItem(
            UUID agentId,
            String fullName,
            long openAssignedCount
    ) {}

    public record SupervisorMetricsResponse(
            long totalTickets,
            Map<String, Long> countByState,
            Map<String, Long> ageingBuckets,
            List<AgentWorkloadItem> agentWorkload
    ) {}
}