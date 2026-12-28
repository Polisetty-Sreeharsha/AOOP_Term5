// Agent.java
package com.supportticket.domain.identity;

public class Agent extends User {
    public Agent(UserId id, String fullName, String email, boolean active) {
        super(id, fullName, email, Role.AGENT, active);
    }
}