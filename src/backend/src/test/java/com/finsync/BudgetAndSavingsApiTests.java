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
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BudgetAndSavingsApiTests {

    @Value("${local.server.port}") int port;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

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
    void budgetsExcludeGroupMovementsAllowWeeklyAndMonthlyAndComputeUncappedUsage() throws Exception {
        Account alice = account("AliceBudget");

        Reply walletRes = call("POST", "/wallets", Map.of(
                "name", "Cash VND", "type", "CASH", "currencyCode", "VND", "openingBalance", 2000000
        ), alice.access());
        assertEquals(201, walletRes.status());
        String walletId = walletRes.body().get("id").stringValue();

        // Monthly and weekly budgets coexist for same category and currency
        Reply monthly = call("POST", "/budgets", Map.of(
                "categoryId", FOOD_CAT,
                "currencyCode", "VND",
                "periodType", "MONTHLY",
                "referenceDate", "2026-12-15",
                "limitAmount", 1000000
        ), alice.access());
        assertEquals(201, monthly.status(), monthly.toString());
        assertEquals("2026-12-01", monthly.body().get("periodStart").stringValue());
        assertEquals("2026-12-31", monthly.body().get("periodEnd").stringValue());
        String monthlyId = monthly.body().get("id").stringValue();

        Reply weekly = call("POST", "/budgets", Map.of(
                "categoryId", FOOD_CAT,
                "currencyCode", "VND",
                "periodType", "WEEKLY",
                "referenceDate", "2026-12-02",
                "limitAmount", 300000
        ), alice.access());
        assertEquals(201, weekly.status(), weekly.toString());
        assertEquals("2026-11-30", weekly.body().get("periodStart").stringValue());
        assertEquals("2026-12-06", weekly.body().get("periodEnd").stringValue());
        String weeklyId = weekly.body().get("id").stringValue();

        // Duplicate period rejected with 409
        assertEquals(409, call("POST", "/budgets", Map.of(
                "categoryId", FOOD_CAT,
                "currencyCode", "VND",
                "periodType", "MONTHLY",
                "referenceDate", "2026-12-20",
                "limitAmount", 900000
        ), alice.access()).status());

        // Personal expense of 400,000 exceeds weekly 300,000 limit (133.33% uncapped)
        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", walletId,
                "categoryId", FOOD_CAT,
                "type", "EXPENSE",
                "amount", 400000,
                "transactionDate", "2026-12-02",
                "title", "Groceries"
        ), alice.access()).status());

        // Soft-deleted expense must NOT count
        Reply deletedTx = call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", walletId,
                "categoryId", FOOD_CAT,
                "type", "EXPENSE",
                "amount", 200000,
                "transactionDate", "2026-12-02",
                "title", "Cancelled order"
        ), alice.access());
        assertEquals(201, deletedTx.status());
        assertEquals(200, call("DELETE", "/transactions/" + deletedTx.body().get("id").stringValue(), null, alice.access()).status());

        // GROUP_MOVEMENT must NOT count toward personal budget
        Reply grp = call("POST", "/groups", Map.of(
                "name", "Dinner", "currencyCode", "VND", "guestMemberNames", List.of("Bob")
        ), alice.access());
        String groupId = grp.body().get("id").stringValue();
        String aliceMemberId = grp.body().get("members").get(0).get("id").stringValue();
        String bobMemberId = grp.body().get("members").get(1).get("id").stringValue();
        Reply grpExp = call("POST", "/groups/" + groupId + "/expenses", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "categoryId", FOOD_CAT,
                "paidByMemberId", aliceMemberId,
                "title", "Team Lunch",
                "amount", 500000,
                "expenseDate", "2026-12-02",
                "fundingSource", "MEMBERS",
                "splitMode", "EQUAL",
                "splits", List.of(Map.of("memberId", aliceMemberId), Map.of("memberId", bobMemberId))
        ), alice.access());
        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", walletId,
                "type", "EXPENSE",
                "scope", "GROUP_MOVEMENT",
                "amount", 500000,
                "transactionDate", "2026-12-02",
                "groupExpenseId", grpExp.body().get("id").stringValue()
        ), alice.access()).status());

        Reply fetchedWeekly = call("GET", "/budgets/" + weeklyId, null, alice.access());
        assertEquals(200, fetchedWeekly.status());
        assertEquals("400000.00", fetchedWeekly.body().get("spentAmount").stringValue());
        assertEquals("133.33", fetchedWeekly.body().get("usagePercent").stringValue());
        assertEquals("EXCEEDED", fetchedWeekly.body().get("alertLevel").stringValue());

        Reply drilldown = call("GET", "/budgets/" + monthlyId + "/transactions", null, alice.access());
        assertEquals(200, drilldown.status());
        assertEquals(1, drilldown.body().get("totalElements").intValue());
        assertEquals("Groceries", drilldown.body().get("content").get(0).get("title").stringValue());

        // Optimistic lock + archive/unarchive
        long version = monthly.body().get("version").longValue();
        assertEquals(409, call("PATCH", "/budgets/" + monthlyId, Map.of(
                "version", version + 99,
                "limitAmount", 1200000
        ), alice.access()).status());
        assertEquals(200, call("PATCH", "/budgets/" + monthlyId, Map.of(
                "version", version,
                "limitAmount", 1200000
        ), alice.access()).status());
        assertEquals(200, call("POST", "/budgets/" + monthlyId + "/archive", null, alice.access()).status());
        assertEquals(200, call("POST", "/budgets/" + monthlyId + "/unarchive", null, alice.access()).status());
    }

    @Test
    void savingsGoalsEnforceAllocationsReleasesIdempotencyAndWalletReserveGuardrails() throws Exception {
        Account alice = account("AliceSavings");

        Reply primary = call("POST", "/wallets", Map.of(
                "name", "Primary Bank", "type", "BANK", "currencyCode", "VND", "openingBalance", 1000000
        ), alice.access());
        assertEquals(201, primary.status());
        String primaryId = primary.body().get("id").stringValue();
        long primaryVersion = primary.body().get("version").longValue();

        Reply secondary = call("POST", "/wallets", Map.of(
                "name", "Backup Cash", "type", "CASH", "currencyCode", "VND", "openingBalance", 0
        ), alice.access());
        assertEquals(201, secondary.status());
        String secondaryId = secondary.body().get("id").stringValue();

        Reply incomeRes = call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", primaryId,
                "categoryId", SALARY_CAT,
                "type", "INCOME",
                "amount", 500000,
                "transactionDate", "2026-12-01",
                "title", "Part-time"
        ), alice.access());
        assertEquals(201, incomeRes.status());
        String incomeId = incomeRes.body().get("id").stringValue();
        // Total balance in primary = 1,500,000

        Reply goalRes = call("POST", "/savings-goals", Map.of(
                "name", "Laptop",
                "currencyCode", "VND",
                "targetAmount", 2000000,
                "startDate", "2026-12-01",
                "targetDate", "2027-06-01"
        ), alice.access());
        assertEquals(201, goalRes.status(), goalRes.toString());
        String goalId = goalRes.body().get("id").stringValue();

        // Allocate 1,200,000 -> available drops to 300,000
        UUID allocReq = UUID.randomUUID();
        Reply alloc = call("POST", "/savings-goals/" + goalId + "/contributions", Map.of(
                "requestId", allocReq.toString(),
                "walletId", primaryId,
                "type", "ALLOCATE",
                "amount", 1200000,
                "entryDate", "2026-12-01",
                "note", "Initial reserve"
        ), alice.access());
        assertEquals(201, alloc.status(), alloc.toString());

        // Idempotent replay returns same entry; different payload returns 409
        Reply replay = call("POST", "/savings-goals/" + goalId + "/contributions", Map.of(
                "requestId", allocReq.toString(),
                "walletId", primaryId,
                "type", "ALLOCATE",
                "amount", 1200000,
                "entryDate", "2026-12-01",
                "note", "Initial reserve"
        ), alice.access());
        assertEquals(201, replay.status());
        assertEquals(alloc.body().get("id").stringValue(), replay.body().get("id").stringValue());
        assertEquals(409, call("POST", "/savings-goals/" + goalId + "/contributions", Map.of(
                "requestId", allocReq.toString(),
                "walletId", primaryId,
                "type", "ALLOCATE",
                "amount", 1100000,
                "entryDate", "2026-12-01"
        ), alice.access()).status());

        // Verify zero extra personal_transactions were created by savings contribution
        Integer txCount = jdbc.queryForObject(
                "select count(*) from personal_transactions where wallet_id = ?",
                Integer.class, UUID.fromString(primaryId));
        assertEquals(1, txCount);

        // Over-allocate (> 300,000 available) rejected with 422
        assertEquals(422, call("POST", "/savings-goals/" + goalId + "/contributions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", primaryId,
                "type", "ALLOCATE",
                "amount", 400000,
                "entryDate", "2026-12-01"
        ), alice.access()).status());

        // Cross-module §4.5 guardrails while 1,200,000 is reserved (balance = 1,500,000, available = 300,000):
        // 1) EXPENSE > 300,000 rejected (422)
        assertEquals(422, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", primaryId,
                "categoryId", FOOD_CAT,
                "type", "EXPENSE",
                "amount", 350000,
                "transactionDate", "2026-12-01",
                "title", "Over available"
        ), alice.access()).status());

        // 2) Outgoing transfer > 300,000 rejected (422)
        assertEquals(422, call("POST", "/transfers", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "fromWalletId", primaryId,
                "toWalletId", secondaryId,
                "amount", 350000,
                "transferDate", "2026-12-01"
        ), alice.access()).status());

        // 3) Deleting 500,000 INCOME would leave balance 1,000,000 < 1,200,000 -> rejected (422)
        assertEquals(422, call("DELETE", "/transactions/" + incomeId, null, alice.access()).status());

        // 4) Decreasing openingBalance from 1,000,000 to 600,000 -> balance 1,100,000 < 1,200,000 -> rejected (422)
        assertEquals(422, call("PATCH", "/wallets/" + primaryId, Map.of(
                "version", primaryVersion,
                "openingBalance", 600000
        ), alice.access()).status());

        // 5) Archiving wallet or goal with reserved > 0 -> rejected (409)
        assertEquals(409, call("POST", "/wallets/" + primaryId + "/archive", null, alice.access()).status());
        assertEquals(409, call("POST", "/savings-goals/" + goalId + "/archive", null, alice.access()).status());

        // Over-release rejected (422), exact release succeeds, then goal & wallet can archive
        assertEquals(422, call("POST", "/savings-goals/" + goalId + "/contributions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", primaryId,
                "type", "RELEASE",
                "amount", 1300000,
                "entryDate", "2026-12-01"
        ), alice.access()).status());

        assertEquals(201, call("POST", "/savings-goals/" + goalId + "/contributions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", primaryId,
                "type", "RELEASE",
                "amount", 1200000,
                "entryDate", "2026-12-01"
        ), alice.access()).status());

        assertEquals(200, call("POST", "/savings-goals/" + goalId + "/archive", null, alice.access()).status());
        assertEquals(200, call("POST", "/wallets/" + primaryId + "/archive", null, alice.access()).status());
    }
}
