package com.supportticket.infrastructure.ai;

import com.supportticket.domain.ticketing.UrgencyLevel;
import com.supportticket.infrastructure.ai.AiTriageProvider.TriageResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RuleBasedAiTriageProviderTest {

    private final RuleBasedAiTriageProvider provider = new RuleBasedAiTriageProvider();

    @Test
    void classifiesBillingHigh() {
        TriageResult result = provider.analyze("Duplicate charge", "I was charged twice on my invoice");

        assertEquals("BILLING", result.category());
        assertEquals(UrgencyLevel.HIGH, result.urgency());
        assertEquals("rule-based-v1", result.providerMetadata());
        assertTrue(result.draftReply().contains("Best regards,\nSupport Team"));
    }

    @Test
    void classifiesAccountAccessHigh() {
        TriageResult result = provider.analyze("Login issue", "Cannot login, forgot password");

        assertEquals("ACCOUNT_ACCESS", result.category());
        assertEquals(UrgencyLevel.HIGH, result.urgency());
    }

    @Test
    void classifiesTechnicalIncidentCritical() {
        TriageResult result = provider.analyze("Production outage", "Main API is down for all users");

        assertEquals("TECHNICAL_INCIDENT", result.category());
        assertEquals(UrgencyLevel.CRITICAL, result.urgency());
    }

    @Test
    void classifiesFeatureRequestLow() {
        TriageResult result = provider.analyze("Feature request", "Please add dark mode");

        assertEquals("FEATURE_REQUEST", result.category());
        assertEquals(UrgencyLevel.LOW, result.urgency());
    }

    @Test
    void defaultsToGeneralInquiryMedium() {
        TriageResult result = provider.analyze("Test 4", "....");

        assertEquals("GENERAL_INQUIRY", result.category());
        assertEquals(UrgencyLevel.MEDIUM, result.urgency());
        assertEquals("rule-based-v1", result.providerMetadata());
    }

    @Test
    void handlesNullInputsSafely() {
        TriageResult result = provider.analyze(null, null);

        assertEquals("GENERAL_INQUIRY", result.category());
        assertEquals(UrgencyLevel.MEDIUM, result.urgency());
        assertFalse(result.draftReply().isBlank());
    }
}