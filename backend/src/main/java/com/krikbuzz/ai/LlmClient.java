package com.krikbuzz.ai;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Any OpenAI-compatible endpoint (Groq, OpenRouter, Gemini). Failure is always "empty", never an exception. */
@Component
public class LlmClient {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final JsonMapper mapper;
    private final String baseUrl;
    private final String key;
    private final String model;

    public LlmClient(JsonMapper mapper, @Value("${app.llm.base-url}") String baseUrl,
                     @Value("${app.llm.api-key}") String key, @Value("${app.llm.model}") String model) {
        this.mapper = mapper;
        this.baseUrl = baseUrl;
        this.key = key;
        this.model = model;
    }

    public Optional<String> complete(String system, String user, int timeoutSeconds) {
        if (key.isBlank()) return Optional.empty();
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("temperature", 0.6);
            body.put("max_tokens", 1500);
            if (model.contains("gpt-oss")) body.put("reasoning_effort", "low");
            body.put("messages", List.of(Map.of("role", "system", "content", system),
                    Map.of("role", "user", "content", user)));
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Authorization", "Bearer " + key)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                LoggerFactory.getLogger(LlmClient.class).warn("LLM returned HTTP {}", response.statusCode());
                return Optional.empty();
            }
            String text = mapper.readTree(response.body()).path("choices").path(0).path("message").path("content")
                    .asString("").trim();
            return text.isEmpty() ? Optional.empty() : Optional.of(text);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            LoggerFactory.getLogger(LlmClient.class).warn("LLM call failed: {}", e.toString());
            return Optional.empty();
        }
    }
}
