package com.finsync;

import com.finsync.service.impl.HttpAiAdvisoryClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class HttpAiAdvisoryClientTests {
    @Test
    void postsAuthenticatedJsonWithoutH2cUpgradeAndDoesNotRetryInvalidInput() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var requests = new AtomicInteger();
        server.createContext("/api/v1/advisory/analyze", exchange -> {
            try (exchange) {
                requests.incrementAndGet();
                var headers = exchange.getRequestHeaders();
                var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                if (!exchange.getRequestMethod().equals("POST") || headers.containsKey("Upgrade")
                        || !"test-token".equals(headers.getFirst("X-Internal-Token"))
                        || !"application/json".equals(headers.getFirst("Content-Type"))) {
                    exchange.sendResponseHeaders(400, -1);
                } else if (body.equals("{\"currency_code\":\"VND\"}")) {
                    byte[] result = "{\"summary\":\"ok\"}".getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(200, result.length);
                    exchange.getResponseBody().write(result);
                } else {
                    exchange.sendResponseHeaders(422, -1);
                }
            }
        });
        server.start();
        try {
            var client = new HttpAiAdvisoryClient(new ObjectMapper(),
                    "http://127.0.0.1:" + server.getAddress().getPort(), "test-token", 5, 1);
            assertEquals("ok", client.analyze(Map.of("currency_code", "VND")).orElseThrow().get("summary"));
            assertTrue(client.analyze(Map.of()).isEmpty());
            assertEquals(2, requests.get());
        } finally {
            server.stop(0);
        }
    }
}
