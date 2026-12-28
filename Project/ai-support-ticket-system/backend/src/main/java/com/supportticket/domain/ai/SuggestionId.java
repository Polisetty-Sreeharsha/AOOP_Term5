// ai\SuggestionId.java
package com.supportticket.domain.ai;

import java.util.Objects;
import java.util.UUID;

public record SuggestionId(UUID value) {
    public SuggestionId {
        Objects.requireNonNull(value, "SuggestionId cannot be null");
    }

    public static SuggestionId generate() {
        return new SuggestionId(UUID.randomUUID());
    }
}