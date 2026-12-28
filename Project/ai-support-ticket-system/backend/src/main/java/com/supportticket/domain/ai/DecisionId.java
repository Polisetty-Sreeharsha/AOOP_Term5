// ai\DecisionId.java
package com.supportticket.domain.ai;

import java.util.Objects;
import java.util.UUID;

public record DecisionId(UUID value) {
    public DecisionId {
        Objects.requireNonNull(value, "DecisionId cannot be null");
    }

    public static DecisionId generate() {
        return new DecisionId(UUID.randomUUID());
    }
}