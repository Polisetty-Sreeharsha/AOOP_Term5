package com.supportticket.web;

import com.supportticket.application.dto.AuditDtos.AuditDecisionItem;
import com.supportticket.application.dto.AuthDtos.UserResponse;
import com.supportticket.application.dto.TicketDtos.SupervisorMetricsResponse;
import com.supportticket.application.service.SupervisorAuditService;
import com.supportticket.application.service.TicketService;
import com.supportticket.domain.ai.DecisionType;
import com.supportticket.domain.identity.Role;
import com.supportticket.infrastructure.persistence.entity.UserEntity;
import com.supportticket.infrastructure.security.TokenAuthService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/supervisor")
public class SupervisorController {
    private final TicketService ticketService;
    private final SupervisorAuditService supervisorAuditService;
    private final TokenAuthService tokenAuthService;

    public SupervisorController(
            TicketService ticketService,
            SupervisorAuditService supervisorAuditService,
            TokenAuthService tokenAuthService
    ) {
        this.ticketService = ticketService;
        this.supervisorAuditService = supervisorAuditService;
        this.tokenAuthService = tokenAuthService;
    }

    @GetMapping("/metrics")
    public SupervisorMetricsResponse metrics(
            @RequestHeader(value = "Authorization", required = false) String authHeader
    ) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        tokenAuthService.requireRole(user, Role.SUPERVISOR);
        return ticketService.getSupervisorMetrics();
    }

    @GetMapping("/agents")
    public List<UserResponse> activeAgents(
            @RequestHeader(value = "Authorization", required = false) String authHeader
    ) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        tokenAuthService.requireRole(user, Role.SUPERVISOR);
        return ticketService.listActiveAgents();
    }

    @GetMapping("/audit-decisions")
    public List<AuditDecisionItem> auditDecisions(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(required = false) DecisionType decisionType
    ) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        tokenAuthService.requireRole(user, Role.SUPERVISOR);
        return supervisorAuditService.listAuditDecisions(decisionType);
    }
}