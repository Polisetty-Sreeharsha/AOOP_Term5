package com.supportticket.infrastructure.ai;

import com.supportticket.domain.ticketing.UrgencyLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
@Primary
public class GeminiAiTriageProvider implements AiTriageProvider {

    private static final Logger log = LoggerFactory.getLogger(GeminiAiTriageProvider.class);

    private static final List<String> ALLOWED_CATEGORIES = List.of(
            "BILLING",
            "ACCOUNT_ACCESS",
            "TECHNICAL_INCIDENT",
            "FEATURE_REQUEST",
            "GENERAL_INQUIRY"
    );

    private static final String SYSTEM_INSTRUCTION = """
            You are a customer support triage assistant.
            Analyze the support ticket subject and description and return JSON matching the schema:
            - category: one of BILLING, ACCOUNT_ACCESS, TECHNICAL_INCIDENT, FEATURE_REQUEST, GENERAL_INQUIRY
            - urgency: one of LOW (test/minor/feature), MEDIUM (standard issue), HIGH (blocked login, payment failure, crash), CRITICAL (outage, security breach, data loss)
            - draftReply: a polite, specific, actionable reply (2-4 sentences) referencing the exact details mentioned in the ticket. Avoid generic filler when specifics exist. End on a new paragraph with "\n\nBest regards,\nSupport Team". Do not invent account numbers, refunds, or promises requiring verification.
            """;

    private final RuleBasedAiTriageProvider fallbackProvider;
    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final int timeoutSeconds;
    private final HttpClient httpClient;
    private final JsonMapper jsonMapper;

    public GeminiAiTriageProvider(
            RuleBasedAiTriageProvider fallbackProvider,
            @Value("${ai.gemini.api-key:}") String apiKey,
            @Value("${ai.gemini.model:gemini-3.5-flash-lite}") String model,
            @Value("${ai.gemini.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl,
            @Value("${ai.gemini.timeout-seconds:20}") int timeoutSeconds
    ) {
        this.fallbackProvider = fallbackProvider;
        this.apiKey = cleanKey(apiKey);
        this.model = (model == null || model.isBlank()) ? "gemini-3.5-flash-lite" : model.trim();
        this.baseUrl = (baseUrl == null || baseUrl.isBlank())
                ? "https://generativelanguage.googleapis.com/v1beta"
                : baseUrl.trim();
        this.timeoutSeconds = Math.max(5, timeoutSeconds);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.min(this.timeoutSeconds, 10)))
                .build();
        this.jsonMapper = JsonMapper.builder().build();

        if (this.apiKey.isEmpty()) {
            log.warn("AI Triage initialized: GEMINI_API_KEY is NOT set — using rule-based-v1 fallback");
        } else {
            log.info("AI Triage initialized: Gemini enabled (model={}, keyLength={})", this.model, this.apiKey.length());
        }
    }

    @Override
    public TriageResult analyze(String subject, String description) {
        if (apiKey.isEmpty()) {
            log.warn("Skipping Gemini API (no key configured); using rule-based-v1 fallback");
            return fallback(subject, description, "no-key");
        }

        String requestBody;
        URI uri;
        try {
            requestBody = buildRequestBody(subject, description);
            String cleanBase = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
            String encodedModel = URLEncoder.encode(model, StandardCharsets.UTF_8);
            uri = URI.create(cleanBase + "/models/" + encodedModel + ":generateContent");
        } catch (Exception ex) {
            log.warn("Failed to build Gemini request ({}); falling back", ex.getClass().getSimpleName());
            return fallback(subject, description, "error");
        }

        log.info("Calling Gemini API (model={}) for subject='{}'", model, safeSnippet(subject, 60));

        for (int attempt = 1; attempt <= 2; attempt++) {
            long startMs = System.currentTimeMillis();
            try {
                HttpRequest request = HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(timeoutSeconds))
                        .header("Content-Type", "application/json")
                        .header("x-goog-api-key", apiKey)
                        .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                        .build();

                HttpResponse<String> response = httpClient.send(
                        request,
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
                );

                long elapsedMs = System.currentTimeMillis() - startMs;
                int status = response.statusCode();

                if (status >= 200 && status < 300) {
                    TriageResult parsed = parseResponse(response.body(), subject, description);
                    if (!parsed.providerMetadata().startsWith("rule-based-v1")) {
                        log.info(
                                "Gemini API SUCCEEDED in {}ms (attempt={}) -> category={}, urgency={}",
                                elapsedMs, attempt, parsed.category(), parsed.urgency()
                        );
                    }
                    return parsed;
                }

                String[] err = extractErrorDetails(response.body());
                log.warn(
                        "Gemini API returned HTTP {} in {}ms (attempt={}, status={}, msg='{}')",
                        status, elapsedMs, attempt, err[0], err[1]
                );

                if (isTransientStatus(status) && attempt == 1) {
                    log.info("Retrying Gemini API once in 1500ms...");
                    Thread.sleep(1500);
                    continue;
                }

                return fallback(subject, description, "http-" + status);
            } catch (HttpTimeoutException ex) {
                log.warn("Gemini API timed out after {}s (attempt={})", timeoutSeconds, attempt);
                if (attempt == 1) {
                    continue;
                }
                return fallback(subject, description, "timeout");
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                log.warn("Gemini API call interrupted; falling back to rule-based-v1");
                return fallback(subject, description, "interrupted");
            } catch (Exception ex) {
                log.warn("Gemini API call failed ({}); falling back to rule-based-v1", ex.getClass().getSimpleName());
                return fallback(subject, description, "error");
            }
        }

        return fallback(subject, description, "error");
    }

    private String buildRequestBody(String subject, String description) {
        String safeSubject = subject == null ? "" : subject.trim();
        String safeDescription = description == null ? "" : description.trim();
        String userPrompt = "Ticket Subject: " + safeSubject + "\n\nTicket Description:\n" + safeDescription;

        Map<String, Object> schema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "category", Map.of(
                                "type", "string",
                                "enum", ALLOWED_CATEGORIES
                        ),
                        "urgency", Map.of(
                                "type", "string",
                                "enum", List.of("LOW", "MEDIUM", "HIGH", "CRITICAL")
                        ),
                        "draftReply", Map.of(
                                "type", "string"
                        )
                ),
                "required", List.of("category", "urgency", "draftReply")
        );

        Map<String, Object> payload = Map.of(
                "systemInstruction", Map.of(
                        "parts", List.of(Map.of("text", SYSTEM_INSTRUCTION))
                ),
                "contents", List.of(Map.of(
                        "role", "user",
                        "parts", List.of(Map.of("text", userPrompt))
                )),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "responseJsonSchema", schema
                )
        );

        return jsonMapper.writeValueAsString(payload);
    }

    private TriageResult parseResponse(String responseBody, String subject, String description) {
        JsonNode root = jsonMapper.readTree(responseBody);
        JsonNode candidates = root.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            log.warn("Gemini API response had no candidates; falling back to rule-based-v1");
            return fallback(subject, description, "bad-response");
        }

        JsonNode parts = candidates.get(0).path("content").path("parts");
        StringBuilder jsonText = new StringBuilder();
        if (parts.isArray()) {
            for (JsonNode part : parts) {
                if (part.path("thought").asBoolean(false)) {
                    continue;
                }
                String text = part.path("text").asString("");
                if (!text.isBlank()) {
                    jsonText.append(text);
                }
            }
        }

        if (jsonText.isEmpty()) {
            log.warn("Gemini API response had empty text part; falling back to rule-based-v1");
            return fallback(subject, description, "bad-response");
        }

        JsonNode triage = jsonMapper.readTree(jsonText.toString());
        String category = normalizeCategory(triage.path("category").asString(""));
        String urgencyRaw = triage.path("urgency").asString("").trim().toUpperCase(Locale.ROOT);
        String draftReply = formatDraftReply(triage.path("draftReply").asString(""));

        UrgencyLevel urgency;
        try {
            urgency = UrgencyLevel.valueOf(urgencyRaw);
        } catch (IllegalArgumentException ex) {
            log.warn("Gemini API returned unexpected urgency '{}'; falling back to rule-based-v1", urgencyRaw);
            return fallback(subject, description, "bad-response");
        }

        if (draftReply.isBlank()) {
            log.warn("Gemini API returned blank draftReply; falling back to rule-based-v1");
            return fallback(subject, description, "bad-response");
        }

        return new TriageResult(category, urgency, draftReply, model);
    }

    private String cleanKey(String raw) {
        if (raw == null) {
            return "";
        }
        String k = raw.trim();
        if ((k.startsWith("\"") && k.endsWith("\"")) || (k.startsWith("'") && k.endsWith("'"))) {
            if (k.length() >= 2) {
                k = k.substring(1, k.length() - 1).trim();
            }
        }
        if (k.isEmpty() || k.startsWith("<") || k.equalsIgnoreCase("your_gemini_api_key")) {
            return "";
        }
        return k;
    }

    private String formatDraftReply(String reply) {
        if (reply == null) {
            return "";
        }
        return reply.trim().replaceAll("([^\\n])\\s+(Best regards,)", "$1\n\n$2");
    }

    private boolean isTransientStatus(int status) {
        return status == 429 || status == 500 || status == 502 || status == 503 || status == 504;
    }

    private String[] extractErrorDetails(String body) {
        if (body == null || body.isBlank()) {
            return new String[]{"", "empty-body"};
        }
        try {
            JsonNode errNode = jsonMapper.readTree(body).path("error");
            String status = errNode.path("status").asString("");
            String message = safeSnippet(errNode.path("message").asString(""), 180);
            return new String[]{status, message};
        } catch (Exception ex) {
            return new String[]{"", "unparseable-error-body"};
        }
    }

    private String safeSnippet(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        String cleaned = value.replaceAll("[\\r\\n]+", " ").trim();
        return cleaned.length() > maxLen ? cleaned.substring(0, maxLen) + "..." : cleaned;
    }

    private String normalizeCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            return "GENERAL_INQUIRY";
        }
        String normalized = raw.trim()
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        return normalized.isBlank() ? "GENERAL_INQUIRY" : normalized;
    }

    private TriageResult fallback(String subject, String description, String reason) {
        TriageResult result = fallbackProvider.analyze(subject, description);
        return new TriageResult(
                result.category(),
                result.urgency(),
                result.draftReply(),
                result.providerMetadata() + " (fallback: " + reason + ")"
        );
    }
}