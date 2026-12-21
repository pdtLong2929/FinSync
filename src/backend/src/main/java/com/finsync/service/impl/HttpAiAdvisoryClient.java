package com.finsync.service.impl;

import com.finsync.service.AiAdvisoryClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/** HTTP client for the Python FastAPI/Gemini advisory microservice (30s timeout + 1 retry). */
@Slf4j
@Component
public class HttpAiAdvisoryClient implements AiAdvisoryClient {

    private final ObjectMapper json;
    private final String baseUrl;
    private final String internalToken;
    private final int timeoutSeconds;
    private final int maxRetries;
    private final HttpClient http;

    public HttpAiAdvisoryClient(
            ObjectMapper json,
            @Value("${finsync.ai.base-url:}") String baseUrl,
            @Value("${finsync.ai.internal-token:}") String internalToken,
            @Value("${finsync.ai.timeout-seconds:30}") int timeoutSeconds,
            @Value("${finsync.ai.max-retries:1}") int maxRetries
    ) {
        this.json = json;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        this.internalToken = internalToken == null ? "" : internalToken.trim();
        this.timeoutSeconds = Math.max(1, timeoutSeconds);
        this.maxRetries = Math.max(0, maxRetries);
        this.http = HttpClient.newBuilder()
                // Uvicorn rejects the JDK client's cleartext h2c upgrade with a JSON body.
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(Math.min(10, this.timeoutSeconds)))
                .build();
    }

    @Override
    public Optional<Map<String, Object>> analyze(Map<String, Object> anonymizedPayload) {
        if (baseUrl.isEmpty()) {
            return Optional.empty();
        }
        URI endpoint = URI.create(baseUrl + "/api/v1/advisory/analyze");
        int attempts = maxRetries + 1;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                String body = json.writeValueAsString(anonymizedPayload);
                var reqBuilder = HttpRequest.newBuilder(endpoint)
                        .timeout(Duration.ofSeconds(timeoutSeconds))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body));
                if (!internalToken.isEmpty()) {
                    reqBuilder.header("X-Internal-Token", internalToken);
                }
                HttpResponse<String> response = http.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() >= 200 && response.statusCode() < 300
                        && response.body() != null && !response.body().isBlank()) {
                    Map<String, Object> parsed = json.readValue(
                            response.body(), new TypeReference<Map<String, Object>>() {});
                    return Optional.of(parsed);
                }
                if (response.statusCode() >= 400 && response.statusCode() < 500) {
                    log.warn("AI advisory request rejected with status {}", response.statusCode());
                    return Optional.empty();
                }
                log.warn("AI advisory microservice returned status {} on attempt {}/{}",
                        response.statusCode(), attempt, attempts);
            } catch (Exception ex) {
                log.warn("AI advisory call failed on attempt {}/{}: {}", attempt, attempts, ex.getMessage());
                if (ex instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        return Optional.empty();
    }
}
