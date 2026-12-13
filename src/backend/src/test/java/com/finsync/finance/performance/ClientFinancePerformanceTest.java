package com.finsync.finance.performance;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ClientFinancePerformanceTest {

    private static final int SAMPLE_COUNT = 40;
    private static final HttpClient CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build();

    @Test
    void overviewAndTransactionListP95MeetSc009ReadTarget() throws Exception {
        String token = System.getenv("FINSYNC_PERF_BEARER_TOKEN");
        assumeTrue(token != null && !token.isBlank(),
            "Set FINSYNC_PERF_BEARER_TOKEN to run the authenticated end-to-end read benchmark.");
        String baseUrl = baseUrl();
        List<Long> overview = measureGet(baseUrl + "v1/overview", token);
        List<Long> transactions = measureGet(baseUrl + "v1/transactions?pageSize=25", token);

        assertTrue(percentile95(overview) < 2_000,
            "Overview p95 must be below 2 seconds; measured " + percentile95(overview) + " ms.");
        assertTrue(percentile95(transactions) < 2_000,
            "Transaction-list p95 must be below 2 seconds; measured " + percentile95(transactions) + " ms.");
    }

    @Test
    void confirmedTransactionSaveP95MeetsSc009WriteTarget() throws Exception {
        String token = System.getenv("FINSYNC_PERF_BEARER_TOKEN");
        String payload = System.getenv("FINSYNC_PERF_TRANSACTION_JSON");
        assumeTrue(token != null && !token.isBlank() && payload != null && !payload.isBlank(),
            "Set the bearer token and disposable-account transaction payload to run the write benchmark.");

        List<Long> samples = new ArrayList<>(SAMPLE_COUNT);
        for (int i = 0; i < SAMPLE_COUNT; i++) {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + "v1/transactions"))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();
            long start = System.nanoTime();
            HttpResponse<Void> response = CLIENT.send(request, HttpResponse.BodyHandlers.discarding());
            samples.add(Duration.ofNanos(System.nanoTime() - start).toMillis());
            assertTrue(response.statusCode() >= 200 && response.statusCode() < 300,
                "Transaction save returned HTTP " + response.statusCode() + ".");
        }

        assertTrue(percentile95(samples) < 3_000,
            "Confirmed transaction-save p95 must be below 3 seconds; measured "
                + percentile95(samples) + " ms.");
    }

    private static List<Long> measureGet(String url, String token) throws Exception {
        List<Long> samples = new ArrayList<>(SAMPLE_COUNT);
        for (int i = 0; i < SAMPLE_COUNT; i++) {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
            long start = System.nanoTime();
            HttpResponse<Void> response = CLIENT.send(request, HttpResponse.BodyHandlers.discarding());
            samples.add(Duration.ofNanos(System.nanoTime() - start).toMillis());
            assertTrue(response.statusCode() >= 200 && response.statusCode() < 300,
                "Read request returned HTTP " + response.statusCode() + ".");
        }
        return samples;
    }

    private static long percentile95(List<Long> samples) {
        List<Long> sorted = new ArrayList<>(samples);
        Collections.sort(sorted);
        return sorted.get((int) Math.ceil(sorted.size() * 0.95) - 1);
    }

    private static String baseUrl() {
        String base = System.getenv().getOrDefault("FINSYNC_PERF_BASE_URL", "http://localhost:8080/api/");
        return base.endsWith("/") ? base : base + "/";
    }
}
