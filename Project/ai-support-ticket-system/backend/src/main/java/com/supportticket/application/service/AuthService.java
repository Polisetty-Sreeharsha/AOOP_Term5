package com.supportticket.application.service;

import com.supportticket.application.dto.AuthDtos.*;
import com.supportticket.domain.identity.Role;
import com.supportticket.infrastructure.persistence.entity.UserEntity;
import com.supportticket.infrastructure.persistence.repository.UserJpaRepository;
import com.supportticket.infrastructure.security.ApiException;
import com.supportticket.infrastructure.security.PasswordHasher;
import com.supportticket.infrastructure.security.TokenAuthService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuthService {
    private final UserJpaRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final TokenAuthService tokenAuthService;

    public AuthService(
            UserJpaRepository userRepository,
            PasswordHasher passwordHasher,
            TokenAuthService tokenAuthService
    ) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.tokenAuthService = tokenAuthService;
    }

    @Transactional
    public AuthResponse registerCustomer(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        UserEntity user = new UserEntity(
                UUID.randomUUID(),
                request.fullName().trim(),
                normalizedEmail,
                passwordHasher.hash(request.password()),
                Role.CUSTOMER,
                true
        );
        userRepository.save(user);
        String token = tokenAuthService.issueToken(user.getId());
        return new AuthResponse(token, toUserResponse(user));
    }

    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        UserEntity user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!user.isActive() || !passwordHasher.verify(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        String token = tokenAuthService.issueToken(user.getId());
        return new AuthResponse(token, toUserResponse(user));
    }

    public static UserResponse toUserResponse(UserEntity u) {
        return new UserResponse(u.getId(), u.getFullName(), u.getEmail(), u.getRole(), u.isActive());
    }
}