package com.supportticket.web;

import com.supportticket.application.dto.AiDtos.DecisionResponse;
import com.supportticket.application.dto.AiDtos.SubmitDecisionRequest;
import com.supportticket.application.dto.AiDtos.SuggestionResponse;
import com.supportticket.application.service.AiAssistantService;
import com.supportticket.domain.identity.Role;
import com.supportticket.infrastructure.persistence.entity.UserEntity;
import com.supportticket.infrastructure.security.TokenAuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class AiController {
    private final AiAssistantService aiAssistantService;
    private final TokenAuthService tokenAuthService;

    public AiController(AiAssistantService aiAssistantService, TokenAuthService tokenAuthService) {
        this.aiAssistantService = aiAssistantService;
        this.tokenAuthService = tokenAuthService;
    }

    @PostMapping("/tickets/{ticketId}/ai-suggestions")
    @ResponseStatus(HttpStatus.CREATED)
    public SuggestionResponse generate(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable UUID ticketId
    ) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        tokenAuthService.requireRole(user, Role.AGENT, Role.SUPERVISOR);
        return aiAssistantService.generateSuggestion(user, ticketId);
    }

    @GetMapping("/tickets/{ticketId}/ai-suggestions")
    public List<SuggestionResponse> list(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable UUID ticketId
    ) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        tokenAuthService.requireRole(user, Role.AGENT, Role.SUPERVISOR);
        return aiAssistantService.listSuggestions(user, ticketId);
    }

    @PostMapping("/ai-suggestions/{suggestionId}/decisions")
    @ResponseStatus(HttpStatus.CREATED)
    public DecisionResponse decide(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable UUID suggestionId,
            @Valid @RequestBody SubmitDecisionRequest request
    ) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        tokenAuthService.requireRole(user, Role.AGENT, Role.SUPERVISOR);
        return aiAssistantService.recordDecision(user, suggestionId, request);
    }
}