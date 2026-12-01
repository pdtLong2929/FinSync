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
class NotificationApiTests {

    @Value("${local.server.port}") int port;
    @Autowired ObjectMapper json;

    private final HttpClient http = HttpClient.newHttpClient();
    private static final String PASSWORD = "Demo-Password-123";
    private static final String FOOD_CAT = "11111111-1111-4111-8111-111111111101";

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
    void budgetAlertsDeduplicateAndMarkReadWorkflowsWorkEndToEnd() throws Exception {
        Account alice = account("AliceNotif");

        Reply walletRes = call("POST", "/wallets", Map.of(
                "name", "Cash", "type", "CASH", "currencyCode", "VND", "openingBalance", 2000000
        ), alice.access());
        String walletId = walletRes.body().get("id").stringValue();

        Reply budgetRes = call("POST", "/budgets", Map.of(
                "categoryId", FOOD_CAT,
                "currencyCode", "VND",
                "periodType", "MONTHLY",
                "referenceDate", "2026-12-01",
                "limitAmount", 1000000
        ), alice.access());
        assertEquals(201, budgetRes.status());

        // Single jump directly to 110% emits BOTH BUDGET_80 and BUDGET_100
        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", walletId,
                "categoryId", FOOD_CAT,
                "type", "EXPENSE",
                "amount", 1100000,
                "transactionDate", "2026-12-02",
                "title", "Big grocery"
        ), alice.access()).status());

        // Second expense does NOT duplicate BUDGET_80 or BUDGET_100
        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", walletId,
                "categoryId", FOOD_CAT,
                "type", "EXPENSE",
                "amount", 50000,
                "transactionDate", "2026-12-03",
                "title", "Coffee"
        ), alice.access()).status());

        Reply inbox = call("GET", "/notifications?unreadOnly=true", null, alice.access());
        assertEquals(200, inbox.status());
        assertEquals(2L, inbox.body().get("unreadCount").longValue());
        assertEquals(2, inbox.body().get("content").size());

        String firstId = inbox.body().get("content").get(0).get("id").stringValue();

        // Other user cannot read/mark Alice's notification
        Account bob = account("Intruder");
        assertEquals(404, call("POST", "/notifications/" + firstId + "/read", null, bob.access()).status());

        Reply markedOne = call("POST", "/notifications/" + firstId + "/read", null, alice.access());
        assertEquals(200, markedOne.status());
        assertTrue(markedOne.body().get("read").booleanValue());

        Reply markAll = call("POST", "/notifications/read-all", null, alice.access());
        assertEquals(200, markAll.status());
        assertEquals(1, markAll.body().get("updatedCount").intValue());

        Reply after = call("GET", "/notifications?unreadOnly=true", null, alice.access());
        assertEquals(0L, after.body().get("unreadCount").longValue());
        assertEquals(0, after.body().get("content").size());
    }

    @Test
    void debtReminderRecomputesLiveDebtAndSettlementNotifiesCounterparty() throws Exception {
        Account alice = account("AliceCreditor");
        Account bob = account("BobDebtor");

        Reply grp = call("POST", "/groups", Map.of(
                "name", "Apartment",
                "currencyCode", "VND",
                "guestMemberNames", List.of("Bob")
        ), alice.access());
        assertEquals(201, grp.status());
        String groupId = grp.body().get("id").stringValue();
        String aliceMemberId = grp.body().get("members").get(0).get("id").stringValue();
        String bobMemberId = grp.body().get("members").get(1).get("id").stringValue();

        Reply invite = call("POST", "/groups/" + groupId + "/invitations",
                Map.of("targetMemberId", bobMemberId, "maxUses", 1, "expiresInHours", 24), alice.access());
        assertEquals(201, invite.status());
        assertEquals(200, call("POST", "/groups/invitations/accept",
                Map.of("token", invite.body().get("token").stringValue()), bob.access()).status());

        // Alice pays 300,000 split equally -> Bob owes 150,000
        Reply exp = call("POST", "/groups/" + groupId + "/expenses", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "categoryId", FOOD_CAT,
                "paidByMemberId", aliceMemberId,
                "title", "Utilities",
                "amount", 300000,
                "expenseDate", "2026-12-01",
                "fundingSource", "MEMBERS",
                "splitMode", "EQUAL",
                "splits", List.of(Map.of("memberId", aliceMemberId), Map.of("memberId", bobMemberId))
        ), alice.access());
        assertEquals(201, exp.status());
        String expenseId = exp.body().get("id").stringValue();

        // Bob records partial settlement of 50,000 -> Alice receives SETTLEMENT_RECORDED notification
        assertEquals(201, call("POST", "/groups/" + groupId + "/settlements", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "payerMemberId", bobMemberId,
                "receiverMemberId", aliceMemberId,
                "amount", 50000,
                "settlementDate", "2026-12-01"
        ), bob.access()).status());

        Reply aliceInbox = call("GET", "/notifications", null, alice.access());
        assertEquals(200, aliceInbox.status());
        assertEquals("SETTLEMENT_RECORDED", aliceInbox.body().get("content").get(0).get("type").stringValue());

        // Alice reminds Bob -> notification reflects live recomputed 100000.00 VND (not 150000.00!)
        Reply reminded = call("POST", "/groups/" + groupId + "/expenses/" + expenseId + "/remind",
                Map.of("targetMemberId", bobMemberId), alice.access());
        assertEquals(200, reminded.status(), reminded.toString());
        assertEquals(1, reminded.body().get("sentCount").intValue());
        assertTrue(reminded.body().get("notifications").get(0).get("body").stringValue().contains("100000.00"));

        // Explicit second remind on same day blocked by daily dedup (409)
        assertEquals(409, call("POST", "/groups/" + groupId + "/expenses/" + expenseId + "/remind",
                Map.of("targetMemberId", bobMemberId), alice.access()).status());

        // Batch remind skips already-sent cleanly
        Reply batch = call("POST", "/groups/" + groupId + "/expenses/" + expenseId + "/remind",
                null, alice.access());
        assertEquals(200, batch.status());
        assertEquals(0, batch.body().get("sentCount").intValue());
        assertEquals(1, batch.body().get("skippedAlreadySentCount").intValue());

        // Settle remaining 100,000 -> further remind rejected with 409 NO_OUTSTANDING_DEBT
        assertEquals(201, call("POST", "/groups/" + groupId + "/settlements", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "payerMemberId", bobMemberId,
                "receiverMemberId", aliceMemberId,
                "amount", 100000,
                "settlementDate", "2026-12-01"
        ), bob.access()).status());

        assertEquals(409, call("POST", "/groups/" + groupId + "/expenses/" + expenseId + "/remind",
                null, alice.access()).status());
    }
}
