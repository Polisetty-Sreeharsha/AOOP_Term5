// Supervisor.java
package com.supportticket.domain.identity;

public class Supervisor extends User {
    public Supervisor(UserId id, String fullName, String email, boolean active) {
        super(id, fullName, email, Role.SUPERVISOR, active);
    }
}