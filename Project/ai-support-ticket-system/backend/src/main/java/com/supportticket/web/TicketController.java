package com.supportticket.web;

import com.supportticket.application.dto.TicketDtos.*;
import com.supportticket.application.service.TicketService;
import com.supportticket.domain.identity.Role;
import com.supportticket.infrastructure.persistence.entity.UserEntity;
import com.supportticket.infrastructure.security.TokenAuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {
    private final TicketService ticketService;
    private final TokenAuthService tokenAuthService;

    public TicketController(TicketService ticketService, TokenAuthService tokenAuthService) {
        this.ticketService = ticketService;
        this.tokenAuthService = tokenAuthService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TicketResponse create(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @Valid @RequestBody CreateTicketRequest request
    ) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        tokenAuthService.requireRole(user, Role.CUSTOMER);
        return ticketService.createTicket(user, request);
    }

    @GetMapping
    public List<TicketResponse> list(
            @RequestHeader(value = "Authorization", required = false) String authHeader
    ) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        return ticketService.listPermittedTickets(user);
    }

    @GetMapping("/{id}")
    public TicketDetailResponse detail(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable UUID id
    ) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        return ticketService.getTicketDetail(user, id);
    }

    @PostMapping("/{id}/assign")
    public TicketResponse assign(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable UUID id,
            @Valid @RequestBody AssignTicketRequest request
    ) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        tokenAuthService.requireRole(user, Role.SUPERVISOR);
        return ticketService.assignTicket(user, id, request.agentId());
    }

    @PostMapping("/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse sendMessage(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable UUID id,
            @Valid @RequestBody SendMessageRequest request
    ) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        return ticketService.addMessage(user, id, request);
    }

    @PatchMapping("/{id}/status")
    public TicketResponse updateStatus(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateStatusRequest request
    ) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        tokenAuthService.requireRole(user, Role.AGENT, Role.SUPERVISOR);
        return ticketService.updateStatus(user, id, request.nextState());
    }
}