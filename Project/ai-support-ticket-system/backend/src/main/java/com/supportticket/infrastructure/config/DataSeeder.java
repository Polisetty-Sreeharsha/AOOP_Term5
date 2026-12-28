package com.supportticket.infrastructure.config;

import com.supportticket.domain.identity.Role;
import com.supportticket.infrastructure.persistence.entity.UserEntity;
import com.supportticket.infrastructure.persistence.repository.UserJpaRepository;
import com.supportticket.infrastructure.security.PasswordHasher;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class DataSeeder implements CommandLineRunner {
    private final UserJpaRepository userRepository;
    private final PasswordHasher passwordHasher;

    public DataSeeder(UserJpaRepository userRepository, PasswordHasher passwordHasher) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
    }

    @Override
    public void run(String... args) {
        seedIfMissing("Priya Rao", "agent@support.local", "Agent@123", Role.AGENT);
        seedIfMissing("Arjun Mehta", "supervisor@support.local", "Super@123", Role.SUPERVISOR);
    }

    private void seedIfMissing(String name, String email, String rawPassword, Role role) {
        if (!userRepository.existsByEmail(email)) {
            userRepository.save(new UserEntity(
                    UUID.randomUUID(),
                    name,
                    email,
                    passwordHasher.hash(rawPassword),
                    role,
                    true
            ));
        }
    }
}