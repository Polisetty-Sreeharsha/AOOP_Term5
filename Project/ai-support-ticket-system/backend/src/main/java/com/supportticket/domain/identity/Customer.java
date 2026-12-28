// Customer.java
package com.supportticket.domain.identity;

public class Customer extends User {
    public Customer(UserId id, String fullName, String email, boolean active) {
        super(id, fullName, email, Role.CUSTOMER, active);
    }
}