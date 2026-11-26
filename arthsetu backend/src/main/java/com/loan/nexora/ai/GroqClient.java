package com.loan.nexora.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/**
 * Minimal, dependency-free Groq (OpenAI-compatible chat completions) client.
 * Uses java.net.http so no new Maven dependency is needed. Every failure
 * mode (missing key, timeout, HTTP error, malformed JSON) degrades to
 * Optional.empty() — callers must treat AI as optional, never required.
 * Never logs the API key or full user messages.
 */
@Slf4j
@Component
public class GroqClient {

    @Value("${groq.api.key}")
    private String apiKey;

    @Value("${groq.api.url}")
    private String apiUrl;

    @Value("${groq.model}")
    private String model;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** Asks Groq to answer strictly as a JSON object; returns the parsed JSON, or empty on any failure. */
    public Optional<JsonNode> completeJson(String systemPrompt, String userMessage) {
        return complete(systemPrompt, userMessage, true)
                .flatMap(this::parseJson);
    }

    /** Asks Groq for a short plain-text reply; returns the trimmed text, or empty on any failure. */
    public Optional<String> completeText(String systemPrompt, String userMessage) {
        return complete(systemPrompt, userMessage, false).map(String::trim);
    }

    private Optional<String> complete(String systemPrompt, String userMessage, boolean jsonMode) {
        if (apiKey == null || apiKey.isBlank()) {
            log.debug("Groq API key not configured — skipping AI call");
            return Optional.empty();
        }
        try {
            ObjectNode body = objectMapper.createObjectNode();
            body.put("model", model);
            body.put("temperature", 0.2);
            if (jsonMode) {
                body.putObject("response_format").put("type", "json_object");
            }
            ArrayNode messages = body.putArray("messages");
            messages.addObject().put("role", "system").put("content", systemPrompt);
            messages.addObject().put("role", "user").put("content", userMessage);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(apiUrl))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                log.warn("Groq API returned HTTP {}", response.statusCode());
                return Optional.empty();
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (content.isMissingNode() || !content.isTextual() || content.asText().isBlank()) {
                log.warn("Groq API returned an empty/unexpected response shape");
                return Optional.empty();
            }
            return Optional.of(content.asText());

        } catch (Exception e) {
            // Timeout, connectivity, malformed response, anything else — AI is an
            // enhancement, never a point of failure for the core application.
            log.warn("Groq API call failed: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private Optional<JsonNode> parseJson(String rawContent) {
        try {
            return Optional.of(objectMapper.readTree(rawContent));
        } catch (Exception e) {
            log.warn("Groq returned malformed JSON");
            return Optional.empty();
        }
    }
}
