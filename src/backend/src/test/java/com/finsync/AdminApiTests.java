package com.finsync;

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
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AdminApiTests {

    @Value("${local.server.port}") int port;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    private final HttpClient http = HttpClient.newHttpClient();
    private static final String PASSWORD = "Demo-Password-123";

    record Reply(int status, JsonNode body) {}
    record Account(UUID userId, String email, String accessToken, String refreshToken) {}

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

    private Account account(String name, String clientType) throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        var reg = call("POST", "/auth/register", Map.of("email", email, "password", PASSWORD, "displayName", name), null);
        assertEquals(201, reg.status());
        UUID userId = UUID.fromString(reg.body().get("id").stringValue());
        if ("ADMIN_WEB".equals(clientType)) {
            jdbc.update("update users set role = 'ADMIN' where id = ?", userId);
        }
        var login = call("POST", "/auth/login", Map.of(
                "email", email,
                "password", PASSWORD,
                "clientType", clientType
        ), null);
        assertEquals(200, login.status(), login.toString());
        return new Account(
                userId,
                email,
                login.body().get("accessToken").stringValue(),
                login.body().get("refreshToken").stringValue()
        );
    }

    @Test
    void regularUserForbiddenAndAdminLockUnlockRevokesSessionsWithoutResurrection() throws Exception {
        Account admin = account("AdminUser", "ADMIN_WEB");
        Account victim = account("VictimUser", "MOBILE");

        // Regular user cannot call any /api/v1/admin/** endpoint -> 403 FORBIDDEN
        assertEquals(403, call("GET", "/admin/users", null, victim.accessToken()).status());
        assertEquals(403, call("GET", "/admin/telemetry", null, victim.accessToken()).status());

        // Self-lock rejected -> 409 CANNOT_LOCK_SELF
        assertEquals(409, call("POST", "/admin/users/" + admin.userId() + "/lock",
                Map.of("reason", "Test self lock"), admin.accessToken()).status());

        // Blank reason rejected -> 400 VALIDATION_ERROR
        assertEquals(400, call("POST", "/admin/users/" + victim.userId() + "/lock",
                Map.of("reason", "   "), admin.accessToken()).status());

        // Lock victim -> immediately invalidates existing access & refresh tokens
        Reply locked = call("POST", "/admin/users/" + victim.userId() + "/lock",
                Map.of("reason", "Policy breach"), admin.accessToken());
        assertEquals(200, locked.status(), locked.toString());
        assertEquals("LOCKED", locked.body().get("status").stringValue());
        assertEquals("Policy breach", locked.body().get("lockReason").stringValue());

        // Existing access token fails immediately (401/403) and old refresh token fails (401)
        int walletStatus = call("GET", "/wallets", null, victim.accessToken()).status();
        assertTrue(walletStatus == 401 || walletStatus == 403, "Expected revoked/locked status, got " + walletStatus);
        int refreshWhileLocked = call("POST", "/auth/refresh",
                Map.of("refreshToken", victim.refreshToken()), null).status();
        assertTrue(refreshWhileLocked == 401 || refreshWhileLocked == 403);

        // Unlock victim -> old refresh token MUST stay revoked (never resurrected)
        Reply unlocked = call("POST", "/admin/users/" + victim.userId() + "/unlock",
                Map.of("reason", "Verified owner"), admin.accessToken());
        assertEquals(200, unlocked.status(), unlocked.toString());
        assertEquals("ACTIVE", unlocked.body().get("status").stringValue());
        assertTrue(unlocked.body().get("lockReason").isNull());

        assertEquals(401, call("POST", "/auth/refresh",
                Map.of("refreshToken", victim.refreshToken()), null).status());

        // Fresh login after unlock succeeds
        Reply relogin = call("POST", "/auth/login",
                Map.of("email", victim.email(), "password", PASSWORD), null);
        assertEquals(200, relogin.status());

        // Verify USER_LOCK and USER_UNLOCK audit logs exist without passwordHash
        Reply logs = call("GET", "/admin/audit-logs?targetUserId=" + victim.userId(), null, admin.accessToken());
        assertEquals(200, logs.status(), logs.toString());
        assertEquals(2, logs.body().get("totalElements").intValue());
        String rawLogs = logs.body().toString();
        assertFalse(rawLogs.contains("passwordHash"));
        assertFalse(rawLogs.contains("password_hash"));
    }

    @Test
    void adminCategoryCrudArchiveRestoreAndTelemetryWorkEndToEnd() throws Exception {
        Account admin = account("AdminCat", "ADMIN_WEB");
        Account user = account("RegularCatUser", "MOBILE");

        // Create category
        String uniqueName = "Subscriptions-" + UUID.randomUUID().toString().substring(0, 8);
        Reply created = call("POST", "/admin/categories", Map.of(
                "name", uniqueName,
                "type", "EXPENSE",
                "iconKey", "repeat",
                "colorKey", "blue"
        ), admin.accessToken());
        assertEquals(201, created.status(), created.toString());
        String catId = created.body().get("id").stringValue();
        long version = created.body().get("version").longValue();

        // Duplicate name rejected (409)
        assertEquals(409, call("POST", "/admin/categories", Map.of(
                "name", uniqueName.toLowerCase(),
                "type", "EXPENSE"
        ), admin.accessToken()).status());

        // Version conflict rejected (409), valid update succeeds (200)
        assertEquals(409, call("PATCH", "/admin/categories/" + catId, Map.of(
                "version", version + 10,
                "name", uniqueName + "-v2"
        ), admin.accessToken()).status());

        Reply updated = call("PATCH", "/admin/categories/" + catId, Map.of(
                "version", version,
                "name", uniqueName + "-v2",
                "colorKey", "emerald"
        ), admin.accessToken());
        assertEquals(200, updated.status(), updated.toString());

        // Create a transaction referencing this category, then archive category -> FK & history preserved
        String walletId = call("POST", "/wallets", Map.of(
                "name", "Main", "type", "CASH", "currencyCode", "VND", "openingBalance", 1000000
        ), user.accessToken()).body().get("id").stringValue();
        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", walletId,
                "categoryId", catId,
                "type", "EXPENSE",
                "amount", 50000,
                "transactionDate", "2026-12-04",
                "title", "Streaming"
        ), user.accessToken()).status());

        Reply archived = call("POST", "/admin/categories/" + catId + "/archive", null, admin.accessToken());
        assertEquals(200, archived.status());
        assertTrue(archived.body().get("archived").booleanValue());

        // Public category list excludes archived category, while historical transaction remains readable
        Reply publicCats = call("GET", "/categories?type=EXPENSE", null, user.accessToken());
        assertFalse(publicCats.body().toString().contains(catId));
        assertEquals(1, call("GET", "/transactions?walletId=" + walletId, null, user.accessToken())
                .body().get("totalElements").intValue());

        // Restore category -> reappears in public list
        Reply restored = call("POST", "/admin/categories/" + catId + "/restore", null, admin.accessToken());
        assertEquals(200, restored.status());
        assertFalse(restored.body().get("archived").booleanValue());
        assertTrue(call("GET", "/categories?type=EXPENSE", null, user.accessToken()).body().toString().contains(catId));

        // 4 audit log rows for this category (CREATE, UPDATE, ARCHIVE, RESTORE)
        Reply catLogs = call("GET", "/admin/audit-logs?categoryId=" + catId, null, admin.accessToken());
        assertEquals(200, catLogs.status());
        assertEquals(4, catLogs.body().get("totalElements").intValue());

        // Telemetry exposes aggregate counts only (no private transaction titles or notes)
        Reply telemetry = call("GET", "/admin/telemetry", null, admin.accessToken());
        assertEquals(200, telemetry.status(), telemetry.toString());
        assertTrue(telemetry.body().get("totalUsers").longValue() >= 2);
        assertTrue(telemetry.body().get("activePersonalTransactions").longValue() >= 1);
        assertFalse(telemetry.body().toString().contains("Streaming"));
    }

    @Test
    void adminCanManageReferenceExchangeRatesWithAppendOnlyHistory() throws Exception {
        Account admin = account("RateAdmin", "ADMIN_WEB");
        Account user = account("RateUser", "MOBILE");

        // Regular user can read seeded USD -> VND rate & reference conversion, but cannot access admin endpoints
        Reply publicRates = call("GET", "/exchange-rates", null, user.accessToken());
        assertEquals(200, publicRates.status(), publicRates.toString());
        assertTrue(publicRates.body().toString().contains("25000.000000"));

        Reply initialConvert = call("GET", "/exchange-rates/convert?from=USD&to=VND&amount=10", null, user.accessToken());
        assertEquals(200, initialConvert.status(), initialConvert.toString());
        assertEquals("250000.00", initialConvert.body().get("convertedAmount").stringValue());

        assertEquals(403, call("GET", "/admin/exchange-rates", null, user.accessToken()).status());
        assertEquals(403, call("POST", "/admin/exchange-rates",
                Map.of("baseCurrency", "USD", "targetCurrency", "VND", "rate", 26000), user.accessToken()).status());

        // Validation: negative rate or identical currencies rejected -> 400
        assertEquals(400, call("POST", "/admin/exchange-rates",
                Map.of("baseCurrency", "USD", "targetCurrency", "VND", "rate", 0), admin.accessToken()).status());
        assertEquals(400, call("POST", "/admin/exchange-rates",
                Map.of("baseCurrency", "USD", "targetCurrency", "USD", "rate", 1), admin.accessToken()).status());

        // Admin updates rate via POST (201) and PUT (200) -> append-only history preserved
        Reply postUpdate = call("POST", "/admin/exchange-rates", Map.of(
                "baseCurrency", "USD",
                "targetCurrency", "VND",
                "rate", 25450,
                "source", "VIETCOMBANK_REF",
                "note", "Morning rate update"
        ), admin.accessToken());
        assertEquals(201, postUpdate.status(), postUpdate.toString());
        assertEquals("25450.000000", postUpdate.body().get("rate").stringValue());

        Reply putUpdate = call("PUT", "/admin/exchange-rates", Map.of(
                "baseCurrency", "USD",
                "targetCurrency", "VND",
                "rate", 25500,
                "source", "SBV_CENTRAL",
                "note", "Afternoon rate update"
        ), admin.accessToken());
        assertEquals(200, putUpdate.status(), putUpdate.toString());
        assertEquals("25500.000000", putUpdate.body().get("rate").stringValue());

        Reply overview = call("GET", "/admin/exchange-rates?baseCurrency=USD&targetCurrency=VND", null, admin.accessToken());
        assertEquals(200, overview.status(), overview.toString());
        assertEquals("25500.000000", overview.body().get("currentRates").get(0).get("rate").stringValue());
        String historyRaw = overview.body().get("history").toString();
        assertTrue(overview.body().get("history").size() >= 3);
        assertTrue(historyRaw.contains("25500.000000"));
        assertTrue(historyRaw.contains("25450.000000"));
        assertTrue(historyRaw.contains("25000.000000"));

        // Reference conversion reflects latest rate (both USD -> VND and inverse VND -> USD)
        Reply updatedConvert = call("GET", "/exchange-rates/convert?from=USD&to=VND&amount=10", null, user.accessToken());
        assertEquals(200, updatedConvert.status());
        assertEquals("255000.00", updatedConvert.body().get("convertedAmount").stringValue());
        assertEquals("25500.000000", updatedConvert.body().get("appliedRate").stringValue());

        Reply inverseConvert = call("GET", "/exchange-rates/convert?from=VND&to=USD&amount=255000", null, user.accessToken());
        assertEquals(200, inverseConvert.status(), inverseConvert.toString());
        assertEquals("10.00", inverseConvert.body().get("convertedAmount").stringValue());
    }
}
