package com.supportticket.infrastructure.ai;

import com.supportticket.domain.ticketing.UrgencyLevel;
import org.springframework.stereotype.Component;

@Component
public class RuleBasedAiTriageProvider implements AiTriageProvider {

    @Override
    public TriageResult analyze(String subject, String description) {
        String text = ((subject == null ? "" : subject) + " " + (description == null ? "" : description)).toLowerCase();

        String category = detectCategory(text);
        UrgencyLevel urgency = detectUrgency(text);
        String reply = buildDraftReply(category, urgency);

        return new TriageResult(category, urgency, reply, "rule-based-v1");
    }

    private String detectCategory(String text) {
        if (containsAny(text, "refund", "invoice", "billing", "charge", "payment", "subscription")) {
            return "BILLING";
        }
        if (containsAny(text, "password", "login", "sign in", "locked", "2fa", "account", "access")) {
            return "ACCOUNT_ACCESS";
        }
        if (containsAny(text, "outage", "down", "crash", "error", "bug", "500", "broken", "failed")) {
            return "TECHNICAL_INCIDENT";
        }
        if (containsAny(text, "feature", "enhancement", "suggestion", "add support")) {
            return "FEATURE_REQUEST";
        }
        return "GENERAL_INQUIRY";
    }

    private UrgencyLevel detectUrgency(String text) {
        if (containsAny(text, "outage", "down", "production", "data loss", "security", "breach", "urgent")) {
            return UrgencyLevel.CRITICAL;
        }
        if (containsAny(text, "cannot login", "locked", "charged twice", "failed payment", "crash", "broken")) {
            return UrgencyLevel.HIGH;
        }
        if (containsAny(text, "feature", "question", "how to", "suggestion", "minor")) {
            return UrgencyLevel.LOW;
        }
        return UrgencyLevel.MEDIUM;
    }

    private String buildDraftReply(String category, UrgencyLevel urgency) {
        String opening = urgency == UrgencyLevel.CRITICAL || urgency == UrgencyLevel.HIGH
                ? "Thank you for flagging this promptly. We understand how important this is and have prioritized your request."
                : "Thank you for reaching out to support! We have received your ticket and are reviewing the details.";

        String middle = switch (category) {
            case "BILLING" -> "Our billing team is checking your recent transaction/invoice history and will follow up with the next steps shortly.";
            case "ACCOUNT_ACCESS" -> "To help us verify and restore access securely, please confirm the email address associated with your account and any recent error message you saw.";
            case "TECHNICAL_INCIDENT" -> "Our engineering team is investigating the issue. Could you share the approximate time it occurred and any steps to reproduce it?";
            case "FEATURE_REQUEST" -> "We appreciate the suggestion and have logged it with our product team for review.";
            default -> "A specialist is reviewing your inquiry and will get back to you with a complete update soon.";
        };

        return opening + " " + middle + "\n\nBest regards,\nSupport Team";
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) {
                return true;
            }
        }
        return false;
    }
}