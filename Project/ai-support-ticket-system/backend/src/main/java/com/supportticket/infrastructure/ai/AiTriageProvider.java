package com.supportticket.infrastructure.ai;

import com.supportticket.domain.ticketing.UrgencyLevel;

public interface AiTriageProvider {
    record TriageResult(
            String category,
            UrgencyLevel urgency,
            String draftReply,
            String providerMetadata
    ) {}

    TriageResult analyze(String subject, String description);
}