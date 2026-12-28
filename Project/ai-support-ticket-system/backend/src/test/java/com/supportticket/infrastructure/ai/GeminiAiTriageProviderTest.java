package com.supportticket.infrastructure.ai;

import com.sun.net.httpserver.HttpServer;
import com.supportticket.domain.ticketing.UrgencyLevel;
import com.supportticket.infrastructure.ai.AiTriageProvider.TriageResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class GeminiAiTriageProviderTest {

    private final RuleBasedAiTriageProvider fallback = new RuleBasedAiTriageProvider();
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    @Test
    void fallsBackWhenApiKeyMissingOrPlaceholder() {
        GeminiAiTriageProvider missing = new GeminiAiTriageProvider(
                fallback, "", "gemini-3.5-flash-lite", "http://127.0.0.1:1", 5
        );
        TriageResult r1 = missing.analyze("Invoice issue", "Charged twice on my invoice");
        assertEquals("BILLING", r1.category());
        assertEquals(UrgencyLevel.HIGH, r1.urgency());
        assertEquals("rule-based-v1 (fallback: no-key)", r1.providerMetadata());

        GeminiAiTriageProvider placeholder = new GeminiAiTriageProvider(
                fallback, "\"<your_gemini_api_key>\"", "gemini-3.5-flash-lite", "http://127.0.0.1:1", 5
        );
        TriageResult r2 = placeholder.analyze("Test", "Hello");
        assertEquals("rule-based-v1 (fallback: no-key)", r2.providerMetadata());
    }

    @Test
    void parsesStructuredResponseSkipsThoughtPartAndFormatsSignOff() throws IOException {
        AtomicReference<String> receivedPath = new AtomicReference<>();
        AtomicReference<String> receivedKey = new AtomicReference<>();

        String inner = jsonMapper.writeValueAsString(Map.of(
                "category", "TECHNICAL_INCIDENT",
                "urgency", "HIGH",
                "draftReply", "We are checking the Safari checkout spinner. Best regards,\nSupport Team"
        ));
        String envelope = geminiEnvelope(inner, true);

        startServer((exchange) -> {
            receivedPath.set(exchange.getRequestURI().getPath());
            receivedKey.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
            sendJson(exchange, 200, envelope);
        });

        GeminiAiTriageProvider provider = new GeminiAiTriageProvider(
                fallback, "test-key-123", "gemini-3.5-flash-lite", baseUrl(), 5
        );

        TriageResult result = provider.analyze("Checkout issue", "Button spins forever on Safari");

        assertEquals("/models/gemini-3.5-flash-lite:generateContent", receivedPath.get());
        assertEquals("test-key-123", receivedKey.get());
        assertEquals("TECHNICAL_INCIDENT", result.category());
        assertEquals(UrgencyLevel.HIGH, result.urgency());
        assertEquals("gemini-3.5-flash-lite", result.providerMetadata());
        assertEquals("We are checking the Safari checkout spinner.\n\nBest regards,\nSupport Team", result.draftReply());
    }

    @Test
    void retriesOnceOnTransient503AndSucceeds() throws IOException {
        AtomicInteger attempts = new AtomicInteger();
        String inner = jsonMapper.writeValueAsString(Map.of(
                "category", "BILLING",
                "urgency", "HIGH",
                "draftReply", "We are reviewing your invoice.\n\nBest regards,\nSupport Team"
        ));
        String okEnvelope = geminiEnvelope(inner, false);
        String errBody = jsonMapper.writeValueAsString(Map.of(
                "error", Map.of("status", "UNAVAILABLE", "message", "overloaded")
        ));

        startServer((exchange) -> {
            if (attempts.incrementAndGet() == 1) {
                sendJson(exchange, 503, errBody);
            } else {
                sendJson(exchange, 200, okEnvelope);
            }
        });

        GeminiAiTriageProvider provider = new GeminiAiTriageProvider(
                fallback, "test-key-123", "gemini-3.5-flash-lite", baseUrl(), 5
        );

        TriageResult result = provider.analyze("Invoice issue", "Need help with billing");

        assertEquals(2, attempts.get());
        assertEquals("gemini-3.5-flash-lite", result.providerMetadata());
        assertEquals("BILLING", result.category());
        assertEquals(UrgencyLevel.HIGH, result.urgency());
    }

    @Test
    void fallsBackImmediatelyOnHttp400WithoutRetry() throws IOException {
        AtomicInteger attempts = new AtomicInteger();
        String errBody = jsonMapper.writeValueAsString(Map.of(
                "error", Map.of("status", "INVALID_ARGUMENT", "message", "bad request")
        ));

        startServer((exchange) -> {
            attempts.incrementAndGet();
            sendJson(exchange, 400, errBody);
        });

        GeminiAiTriageProvider provider = new GeminiAiTriageProvider(
                fallback, "test-key-123", "gemini-3.5-flash-lite", baseUrl(), 5
        );

        TriageResult result = provider.analyze("Test", "Hello");

        assertEquals(1, attempts.get());
        assertEquals("rule-based-v1 (fallback: http-400)", result.providerMetadata());
    }

    @Test
    void fallsBackWhenCandidatesEmpty() throws IOException {
        startServer((exchange) -> sendJson(exchange, 200, "{\"candidates\":[]}"));

        GeminiAiTriageProvider provider = new GeminiAiTriageProvider(
                fallback, "test-key-123", "gemini-3.5-flash-lite", baseUrl(), 5
        );

        TriageResult result = provider.analyze("Test", "Hello");
        assertEquals("rule-based-v1 (fallback: bad-response)", result.providerMetadata());
    }

    @Test
    void fallsBackWhenUrgencyInvalid() throws IOException {
        String inner = jsonMapper.writeValueAsString(Map.of(
                "category", "BILLING",
                "urgency", "SEVERE",
                "draftReply", "Checking now.\n\nBest regards,\nSupport Team"
        ));
        String envelope = geminiEnvelope(inner, false);
        startServer((exchange) -> sendJson(exchange, 200, envelope));

        GeminiAiTriageProvider provider = new GeminiAiTriageProvider(
                fallback, "test-key-123", "gemini-3.5-flash-lite", baseUrl(), 5
        );

        TriageResult result = provider.analyze("Test", "Hello");
        assertEquals("rule-based-v1 (fallback: bad-response)", result.providerMetadata());
    }

    @Test
    void fallsBackWhenInnerJsonMalformed() throws IOException {
        String envelope = geminiEnvelope("not valid json", false);
        startServer((exchange) -> sendJson(exchange, 200, envelope));

        GeminiAiTriageProvider provider = new GeminiAiTriageProvider(
                fallback, "test-key-123", "gemini-3.5-flash-lite", baseUrl(), 5
        );

        TriageResult result = provider.analyze("Test", "Hello");
        assertEquals("rule-based-v1 (fallback: error)", result.providerMetadata());
    }

    private String geminiEnvelope(String innerText, boolean includeThought) {
        List<Map<String, Object>> parts = includeThought
                ? List.of(
                        Map.of("text", "internal reasoning", "thought", true),
                        Map.of("text", innerText)
                  )
                : List.of(Map.of("text", innerText));
        Map<String, Object> body = Map.of(
                "candidates", List.of(Map.of("content", Map.of("parts", parts)))
        );
        return jsonMapper.writeValueAsString(body);
    }

    private void startServer(com.sun.net.httpserver.HttpHandler handler) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", handler);
        server.start();
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private void sendJson(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}