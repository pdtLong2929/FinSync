package com.finsync;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AiAdvisoryApiTests {

    @Value("${local.server.port}") int port;
    @Autowired ObjectMapper json;

    private final HttpClient http = HttpClient.newHttpClient();
    private static final String PASSWORD = "Demo-Password-123";
    private static final String FOOD_CAT = "11111111-1111-4111-8111-111111111101";
    private static final String SALARY_CAT = "22222222-2222-4222-8222-222222222201";

    record Reply(int status, JsonNode body) {}
    record Account(UUID userId, String access) {}

    private Reply call(String method, String path, Object payload, String access) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + path))
                .header("Content-Type", "application/json");
        if (access != null) {
            builder.header("Authorization", "Bearer " + access);
        }
        var publisher = payload == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload));
        var res = http.send(builder.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
        return new Reply(res.statusCode(), res.body().isBlank() ? null : json.readTree(res.body()));
    }

    private Account account(String name) throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        var reg = call("POST", "/auth/register", Map.of("email", email, "password", PASSWORD, "displayName", name), null);
        assertEquals(201, reg.status());
        var login = call("POST", "/auth/login", Map.of("email", email, "password", PASSWORD), null);
        assertEquals(200, login.status());
        return new Account(UUID.fromString(reg.body().get("id").stringValue()), login.body().get("accessToken").stringValue());
    }

    @Test
    void aiAnalysisCachingRegenerationPartialBudgetApplyAndRateLimitWorkEndToEnd() throws Exception {
        Account alice = account("AliceAi");

        // 1. Empty analyzed month -> 422 INSUFFICIENT_FINANCIAL_DATA
        assertEquals(422, call("POST", "/ai/analyses", Map.of(
                "month", "2026-12", "currencyCode", "VND", "regenerate", false
        ), alice.access()).status());

        // Seed baseline (2026-10) + analyzed month (2026-11) personal + group data for 2026-12 plan
        String walletId = call("POST", "/wallets", Map.of(
                "name", "Main Bank", "type", "BANK", "currencyCode", "VND", "openingBalance", 10000000
        ), alice.access()).body().get("id").stringValue();

        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", walletId,
                "categoryId", SALARY_CAT,
                "type", "INCOME",
                "amount", 5000000,
                "transactionDate", "2026-10-15",
                "title", "Oct Salary"
        ), alice.access()).status());

        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", walletId,
                "categoryId", FOOD_CAT,
                "type", "EXPENSE",
                "amount", 1500000,
                "transactionDate", "2026-11-10",
                "title", "Nov Food"
        ), alice.access()).status());

        // Add group expense split + GROUP_MOVEMENT (personal spend stays 1,500,000; group spend = 200,000)
        Reply grp = call("POST", "/groups", Map.of(
                "name", "House", "currencyCode", "VND", "guestMemberNames", List.of("Bob")
        ), alice.access());
        String groupId = grp.body().get("id").stringValue();
        String aliceMemberId = grp.body().get("members").get(0).get("id").stringValue();
        String bobMemberId = grp.body().get("members").get(1).get("id").stringValue();
        Reply grpExp = call("POST", "/groups/" + groupId + "/expenses", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "categoryId", FOOD_CAT,
                "paidByMemberId", aliceMemberId,
                "title", "House Food",
                "amount", 400000,
                "expenseDate", "2026-11-12",
                "fundingSource", "MEMBERS",
                "splitMode", "EQUAL",
                "splits", List.of(Map.of("memberId", aliceMemberId), Map.of("memberId", bobMemberId))
        ), alice.access());
        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", walletId,
                "type", "EXPENSE",
                "scope", "GROUP_MOVEMENT",
                "amount", 400000,
                "transactionDate", "2026-11-12",
                "groupExpenseId", grpExp.body().get("id").stringValue()
        ), alice.access()).status());

        // 2. First generation (rate limit count = 1) -> cached row, AI_READY notification emitted
        Reply gen1 = call("POST", "/ai/analyses", Map.of(
                "month", "2026-12", "currencyCode", "VND", "regenerate", false
        ), alice.access());
        assertEquals(200, gen1.status(), gen1.toString());
        assertEquals("BASIC", gen1.body().get("source").stringValue());
        assertEquals(1, gen1.body().get("generationNumber").intValue());
        assertTrue(gen1.body().get("limitedHistory").booleanValue());
        String analysisId = gen1.body().get("id").stringValue();

        // Cached fetch (regenerate=false) does NOT increment generationNumber or consume rate limit
        Reply cached = call("POST", "/ai/analyses", Map.of(
                "month", "2026-12", "currencyCode", "VND", "regenerate", false
        ), alice.access());
        assertEquals(200, cached.status());
        assertEquals(1, cached.body().get("generationNumber").intValue());

        // AI_READY notification emitted
        Reply inbox = call("GET", "/notifications", null, alice.access());
        assertEquals("AI_READY", inbox.body().get("content").get(0).get("type").stringValue());

        // 3. Apply partial budget suggestions: > 5,000,000 income baseline rejected unless overIncomeConfirmed=true
        long version1 = gen1.body().get("version").longValue();
        assertEquals(422, call("POST", "/ai/analyses/" + analysisId + "/apply", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "analysisVersion", version1,
                "generationNumber", 1,
                "overIncomeConfirmed", false,
                "items", List.of(Map.of("categoryId", FOOD_CAT, "limitAmount", 6000000))
        ), alice.access()).status());

        UUID applyReqId = UUID.randomUUID();
        Reply applied = call("POST", "/ai/analyses/" + analysisId + "/apply", Map.of(
                "requestId", applyReqId.toString(),
                "analysisVersion", version1,
                "generationNumber", 1,
                "overIncomeConfirmed", true,
                "items", List.of(Map.of("categoryId", FOOD_CAT, "limitAmount", 6000000))
        ), alice.access());
        assertEquals(200, applied.status(), applied.toString());
        assertEquals(1, applied.body().get("applicationHistory").size());

        // Idempotent retry does not duplicate applicationHistory
        Reply replay = call("POST", "/ai/analyses/" + analysisId + "/apply", Map.of(
                "requestId", applyReqId.toString(),
                "analysisVersion", version1,
                "generationNumber", 1,
                "overIncomeConfirmed", true,
                "items", List.of(Map.of("categoryId", FOOD_CAT, "limitAmount", 6000000))
        ), alice.access()).status() == 200
                ? call("GET", "/ai/analyses/2026-12", null, alice.access())
                : null;
        assertNotNull(replay);
        assertEquals(1, replay.body().get("applicationHistory").size());

        // 4. Regenerate preserves same ID and application_history, increments generationNumber & hits 5/day limit on 6th call
        for (int gen = 2; gen <= 5; gen++) {
            Reply regen = call("POST", "/ai/analyses", Map.of(
                    "month", "2026-12", "regenerate", true
            ), alice.access());
            assertEquals(200, regen.status(), regen.toString());
            assertEquals(analysisId, regen.body().get("id").stringValue());
            assertEquals(gen, regen.body().get("generationNumber").intValue());
            assertEquals(1, regen.body().get("applicationHistory").size());
        }

        // 6th generation call in same day -> 429 AI_RATE_LIMIT_EXCEEDED
        assertEquals(429, call("POST", "/ai/analyses", Map.of(
                "month", "2026-12", "regenerate", true
        ), alice.access()).status());
    }
}
