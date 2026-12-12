package com.example.IRCTC.rag;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/** Calls Google's Gemini Developer API generateContent endpoint. */
@Component
public class GeminiClient {

    private final RestClient client;
    private final String apiKey;
    private final String model;
    private final int maxOutputTokens;

    public GeminiClient(@Qualifier("geminiRestClient") RestClient client,
                        @Value("${rag.gemini.api-key:}") String apiKey,
                        @Value("${rag.gemini.model}") String model,
                        @Value("${rag.gemini.max-output-tokens}") int maxOutputTokens) {
        this.client = client;
        this.apiKey = apiKey;
        this.model = model;
        this.maxOutputTokens = maxOutputTokens;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    @SuppressWarnings("unchecked")
    public String complete(String system, String userPrompt) {
        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", system))),
                "contents", List.of(Map.of(
                        "role", "user",
                        "parts", List.of(Map.of("text", userPrompt)))),
                "generationConfig", Map.of("maxOutputTokens", maxOutputTokens, "temperature", 0.2));

        Map<String, Object> response = client.post()
                .uri("/v1beta/models/{model}:generateContent", model)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});

        if (response == null || !(response.get("candidates") instanceof List<?> candidates) || candidates.isEmpty()) {
            throw new IllegalStateException("Gemini returned no response candidates");
        }
        Object contentValue = ((Map<String, Object>) candidates.get(0)).get("content");
        if (!(contentValue instanceof Map<?, ?> content) || !(content.get("parts") instanceof List<?> parts)) {
            throw new IllegalStateException("Gemini returned no response content");
        }

        StringBuilder answer = new StringBuilder();
        for (Object partValue : parts) {
            if (partValue instanceof Map<?, ?> part && part.get("text") instanceof String text) {
                answer.append(text);
            }
        }
        if (answer.isEmpty()) {
            throw new IllegalStateException("Gemini returned an empty text response");
        }
        return answer.toString();
    }
}
