package com.supportticket.domain.identity;

import java.util.Objects;

public abstract class User {
    private final UserId id;
    private final String fullName;
    private final String email;
    private final Role role;
    private boolean active;

    protected User(UserId id, String fullName, String email, Role role, boolean active) {
        this.id = Objects.requireNonNull(id, "User ID cannot be null");
        this.fullName = requireNonBlank(fullName, "Full name cannot be blank");
        this.email = requireNonBlank(email, "Email cannot be blank").toLowerCase();
        this.role = Objects.requireNonNull(role, "Role cannot be null");
        this.active = active;
    }

    public UserId getId() { return id; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public Role getRole() { return role; }
    public boolean isActive() { return active; }

    public void deactivate() { this.active = false; }
    public void activate() { this.active = true; }

    private static String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }
}