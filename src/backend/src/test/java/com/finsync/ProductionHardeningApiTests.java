package com.finsync;

import com.finsync.config.AdminBootstrapRunner;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProductionHardeningApiTests {

    @Value("${local.server.port}") int port;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired AdminBootstrapRunner adminBootstrapRunner;

    private final HttpClient http = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final String PASSWORD = "Demo-Password-123";

    record Reply(int status, JsonNode body) {}
    record Account(UUID userId, String accessToken) {}

    private Reply call(String method, String path, Object payload, String access) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json");
        if (access != null) {
            builder.header("Authorization", "Bearer " + access);
        }
        var publisher = payload == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload));
        var res = http.send(builder.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
        JsonNode body = null;
        if (res.body() != null && !res.body().isBlank()) {
            try {
                body = json.readTree(res.body());
            } catch (Exception ignored) {
                body = null;
            }
        }
        return new Reply(res.statusCode(), body);
    }

    private Account account(String name, String clientType) throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        var reg = call("POST", "/api/v1/auth/register",
                Map.of("email", email, "password", PASSWORD, "displayName", name), null);
        assertEquals(201, reg.status());
        UUID userId = UUID.fromString(reg.body().get("id").stringValue());
        if ("ADMIN_WEB".equals(clientType)) {
            jdbc.update("update users set role = 'ADMIN' where id = ?", userId);
        }
        var login = call("POST", "/api/v1/auth/login",
                Map.of("email", email, "password", PASSWORD, "clientType", clientType), null);
        assertEquals(200, login.status(), login.toString());
        return new Account(userId, login.body().get("accessToken").stringValue());
    }

    @Test
    void openApiSpecAndSwaggerUiExposeAllFunctionalModules() throws Exception {
        Reply apiDocs = call("GET", "/v3/api-docs", null, null);
        assertEquals(200, apiDocs.status());
        assertNotNull(apiDocs.body());
        assertTrue(apiDocs.body().get("openapi").stringValue().startsWith("3."));
        assertEquals("FinSync Backend REST API", apiDocs.body().get("info").get("title").stringValue());

        JsonNode paths = apiDocs.body().get("paths");
        List<String> expectedPaths = List.of(
                "/api/v1/auth/login",
                "/api/v1/wallets",
                "/api/v1/transactions",
                "/api/v1/transfers",
                "/api/v1/groups",
                "/api/v1/budgets",
                "/api/v1/savings-goals",
                "/api/v1/notifications",
                "/api/v1/reports/personal/cashflow",
                "/api/v1/admin/users",
                "/api/v1/admin/exchange-rates",
                "/api/v1/exchange-rates",
                "/api/v1/ai/analyses"
        );
        for (String expected : expectedPaths) {
            assertTrue(paths.has(expected), "OpenAPI spec missing path: " + expected);
        }

        var swaggerRes = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/swagger-ui/index.html")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, swaggerRes.statusCode());
        assertTrue(swaggerRes.body().contains("swagger-ui"));
    }

    @Test
    void allTwentyTwoTablesExistAndFollowNonCustodialSchema() {
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = 'public'",
                String.class);
        Set<String> tableSet = Set.copyOf(tables);

        List<String> expectedTwentyTwo = List.of(
                "users", "auth_sessions", "password_reset_tokens",
                "categories", "personal_wallets", "personal_transactions",
                "transaction_attachments", "wallet_transfers",
                "groups", "group_members", "group_invitations",
                "group_wallets", "group_fund_entries", "group_expenses",
                "group_expense_splits", "settlements",
                "budgets", "savings_goals", "savings_contributions",
                "notifications", "ai_analyses", "admin_audit_logs",
                "exchange_rates"
        );
        for (String table : expectedTwentyTwo) {
            assertTrue(tableSet.contains(table), "Missing database table: " + table);
        }

        Integer forbiddenColumns = jdbc.queryForObject("""
                select count(*) from information_schema.columns
                where table_schema = 'public'
                  and (column_name like '%card_number%'
                    or column_name like '%cvv%'
                    or column_name like '%bank_pin%'
                    or column_name like '%bank_password%')
                """, Integer.class);
        assertEquals(0, forbiddenColumns);
    }

    @Test
    void adminLockInvalidatesActiveSessionUnderTwoSeconds() throws Exception {
        Account admin = account("QaAdmin", "ADMIN_WEB");
        Account victim = account("QaUser", "MOBILE");

        assertEquals(200, call("GET", "/api/v1/wallets", null, victim.accessToken()).status());

        long startedNanos = System.nanoTime();
        Reply lockRes = call("POST", "/api/v1/admin/users/" + victim.userId() + "/lock",
                Map.of("reason", "QA SLA verification"), admin.accessToken());
        assertEquals(200, lockRes.status());

        int blockedStatus = call("GET", "/api/v1/wallets", null, victim.accessToken()).status();
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);

        assertTrue(blockedStatus == 401 || blockedStatus == 403,
                "Expected blocked status after lock, got " + blockedStatus);
        assertTrue(elapsedMs < 2000L, "Session invalidation took too long: " + elapsedMs + " ms");
    }

    @Test
    void concurrentTransfersAndSavingsAllocationsNeverOverdrawWallet() throws Exception {
        Account alice = account("QaConcurrency", "MOBILE");

        // 1. Concurrent Wallet Transfers
        String sourceId = call("POST", "/api/v1/wallets", Map.of(
                "name", "Source Bank", "type", "BANK", "currencyCode", "VND", "openingBalance", 1000000
        ), alice.accessToken()).body().get("id").stringValue();
        String destId = call("POST", "/api/v1/wallets", Map.of(
                "name", "Dest Cash", "type", "CASH", "currencyCode", "VND", "openingBalance", 0
        ), alice.accessToken()).body().get("id").stringValue();

        try (var pool = Executors.newFixedThreadPool(2)) {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);

            Future<Integer> t1 = pool.submit(() -> {
                ready.countDown();
                go.await();
                return call("POST", "/api/v1/transfers", Map.of(
                        "requestId", UUID.randomUUID().toString(),
                        "fromWalletId", sourceId,
                        "toWalletId", destId,
                        "amount", 700000,
                        "transferDate", "2026-12-04"
                ), alice.accessToken()).status();
            });
            Future<Integer> t2 = pool.submit(() -> {
                ready.countDown();
                go.await();
                return call("POST", "/api/v1/transfers", Map.of(
                        "requestId", UUID.randomUUID().toString(),
                        "fromWalletId", sourceId,
                        "toWalletId", destId,
                        "amount", 700000,
                        "transferDate", "2026-12-04"
                ), alice.accessToken()).status();
            });

            ready.await(5, TimeUnit.SECONDS);
            go.countDown();

            List<Integer> transferStatuses = List.of(t1.get(10, TimeUnit.SECONDS), t2.get(10, TimeUnit.SECONDS));
            assertEquals(1, transferStatuses.stream().filter(s -> s == 201).count(), transferStatuses.toString());
            assertEquals(1, transferStatuses.stream().filter(s -> s == 422).count(), transferStatuses.toString());
        }

        // 2. Concurrent Savings Allocations
        String savWalletId = call("POST", "/api/v1/wallets", Map.of(
                "name", "Savings Bank", "type", "BANK", "currencyCode", "VND", "openingBalance", 1000000
        ), alice.accessToken()).body().get("id").stringValue();
        String goalId = call("POST", "/api/v1/savings-goals", Map.of(
                "name", "Race Goal", "currencyCode", "VND", "targetAmount", 2000000, "startDate", "2026-12-01"
        ), alice.accessToken()).body().get("id").stringValue();

        try (var pool = Executors.newFixedThreadPool(2)) {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);

            Future<Integer> a1 = pool.submit(() -> {
                ready.countDown();
                go.await();
                return call("POST", "/api/v1/savings-goals/" + goalId + "/contributions", Map.of(
                        "requestId", UUID.randomUUID().toString(),
                        "walletId", savWalletId,
                        "type", "ALLOCATE",
                        "amount", 700000,
                        "entryDate", "2026-12-04"
                ), alice.accessToken()).status();
            });
            Future<Integer> a2 = pool.submit(() -> {
                ready.countDown();
                go.await();
                return call("POST", "/api/v1/savings-goals/" + goalId + "/contributions", Map.of(
                        "requestId", UUID.randomUUID().toString(),
                        "walletId", savWalletId,
                        "type", "ALLOCATE",
                        "amount", 700000,
                        "entryDate", "2026-12-04"
                ), alice.accessToken()).status();
            });

            ready.await(5, TimeUnit.SECONDS);
            go.countDown();

            List<Integer> allocStatuses = List.of(a1.get(10, TimeUnit.SECONDS), a2.get(10, TimeUnit.SECONDS));
            assertEquals(1, allocStatuses.stream().filter(s -> s == 201).count(), allocStatuses.toString());
            assertEquals(1, allocStatuses.stream().filter(s -> s == 422).count(), allocStatuses.toString());
        }
    }

    @Test
    void corsPreflightAllowsConfiguredAdminOriginAndRejectsUnknownOrigin() throws Exception {
        HttpRequest allowedPreflight = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/admin/users"))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "Authorization, Content-Type")
                .build();
        HttpResponse<String> allowedRes = http.send(allowedPreflight, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, allowedRes.statusCode());
        assertEquals("http://localhost:5173",
                allowedRes.headers().firstValue("Access-Control-Allow-Origin").orElse(null));

        HttpRequest blockedPreflight = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/admin/users"))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "https://evil.example.com")
                .header("Access-Control-Request-Method", "GET")
                .build();
        HttpResponse<String> blockedRes = http.send(blockedPreflight, HttpResponse.BodyHandlers.ofString());
        assertEquals(403, blockedRes.statusCode());
        assertTrue(blockedRes.headers().firstValue("Access-Control-Allow-Origin").isEmpty());
    }

    @Test
    void adminBootstrapCreatesIdempotentAdminAccountForAdminWebLogin() throws Exception {
        String email = "bootstrap-" + UUID.randomUUID() + "@finsync.local";
        assertTrue(adminBootstrapRunner.bootstrapIfConfigured(email, PASSWORD, "PA5 Bootstrap Admin"));
        assertFalse(adminBootstrapRunner.bootstrapIfConfigured(email, "Other-Password-999", "Should Not Overwrite"));

        Reply login = call("POST", "/api/v1/auth/login",
                Map.of("email", email, "password", PASSWORD, "clientType", "ADMIN_WEB"), null);
        assertEquals(200, login.status(), login.toString());
        String adminToken = login.body().get("accessToken").stringValue();

        Reply telemetry = call("GET", "/api/v1/admin/telemetry", null, adminToken);
        assertEquals(200, telemetry.status(), telemetry.toString());
        assertTrue(telemetry.body().get("adminUsers").asLong() >= 1);
    }
}
