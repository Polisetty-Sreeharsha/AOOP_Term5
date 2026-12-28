package com.supportticket.infrastructure.security;

import com.supportticket.domain.identity.Role;
import com.supportticket.infrastructure.persistence.entity.UserEntity;
import com.supportticket.infrastructure.persistence.repository.UserJpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenAuthService {
    private final UserJpaRepository userRepository;
    private final Map<String, UUID> activeTokens = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public TokenAuthService(UserJpaRepository userRepository) {
        this.userRepository = userRepository;
    }

    public String issueToken(UUID userId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        activeTokens.put(token, userId);
        return token;
    }

    public UserEntity authenticate(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Missing or invalid Authorization header");
        }
        String token = authHeader.substring("Bearer ".length()).trim();
        UUID userId = activeTokens.get(token);
        if (userId == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid or expired session token");
        }
        return userRepository.findById(userId)
                .filter(UserEntity::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User account not found or inactive"));
    }

    public void requireRole(UserEntity user, Role... allowedRoles) {
        for (Role role : allowedRoles) {
            if (user.getRole() == role) {
                return;
            }
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "You do not have permission to perform this action");
    }
}