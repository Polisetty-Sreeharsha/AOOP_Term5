package com.supportticket.web;

import com.supportticket.application.dto.AuthDtos.*;
import com.supportticket.application.service.AuthService;
import com.supportticket.infrastructure.persistence.entity.UserEntity;
import com.supportticket.infrastructure.security.TokenAuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final TokenAuthService tokenAuthService;

    public AuthController(AuthService authService, TokenAuthService tokenAuthService) {
        this.authService = authService;
        this.tokenAuthService = tokenAuthService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.registerCustomer(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public UserResponse me(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        UserEntity user = tokenAuthService.authenticate(authHeader);
        return AuthService.toUserResponse(user);
    }
}