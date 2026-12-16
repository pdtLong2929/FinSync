package com.finsync.analysis.client;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class AiServiceClient {
    private final RestClient restClient;
    private final String serviceToken;

    public AiServiceClient(
        RestClient.Builder builder,
        @Value("${app.ai.url:http://ai-service:8001}") String baseUrl,
        @Value("${app.ai.service-token:}") String serviceToken
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(25));
        this.restClient = builder
            .requestFactory(requestFactory)
            .baseUrl(baseUrl)
            .build();
        this.serviceToken = serviceToken;
    }

    public JsonNode generate(Map<String, Object> input) {
        if (serviceToken == null || serviceToken.isBlank()) {
            throw new IllegalStateException("AI service authentication is not configured.");
        }
        return restClient.post()
            .uri("/internal/v1/analyses")
            .header("X-Service-Token", serviceToken)
            .header(HttpHeaders.CONTENT_TYPE, "application/json")
            .body(input)
            .retrieve()
            .body(JsonNode.class);
    }

    public JsonNode parseBankNotification(Map<String, Object> input) {
        if (serviceToken == null || serviceToken.isBlank()) {
            throw new IllegalStateException("AI service authentication is not configured.");
        }
        return restClient.post()
            .uri("/internal/v1/notifications/parse")
            .header("X-Service-Token", serviceToken)
            .header(HttpHeaders.CONTENT_TYPE, "application/json")
            .body(input)
            .retrieve()
            .body(JsonNode.class);
    }
}
