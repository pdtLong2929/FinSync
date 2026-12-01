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
class PersonalFinanceApiTests {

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
    void multiWalletTransactionsUndoTransfersAndGroupMovementWorkEndToEnd() throws Exception {
        Account alice = account("Alice");

        // 1. Create Bank, Credit Card, and USD wallets
        Reply bankRes = call("POST", "/wallets", Map.of(
                "name", "Main Bank", "type", "BANK", "currencyCode", "VND", "openingBalance", 1000000
        ), alice.access());
        assertEquals(201, bankRes.status(), bankRes.toString());
        String bankId = bankRes.body().get("id").stringValue();

        Reply cardRes = call("POST", "/wallets", Map.of(
                "name", "Visa Card", "type", "CREDIT_CARD", "currencyCode", "VND", "openingBalance", 0
        ), alice.access());
        assertEquals(201, cardRes.status());
        String cardId = cardRes.body().get("id").stringValue();

        Reply usdRes = call("POST", "/wallets", Map.of(
                "name", "USD Pocket", "type", "CASH", "currencyCode", "USD", "openingBalance", 100.50
        ), alice.access());
        assertEquals(201, usdRes.status());

        // 2. Log personal income, credit-card expense, and internal transfer
        Reply inc = call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", bankId,
                "categoryId", SALARY_CAT,
                "type", "INCOME",
                "amount", 500000,
                "transactionDate", "2026-12-01",
                "title", "Bonus"
        ), alice.access());
        assertEquals(201, inc.status(), inc.toString());

        Reply cardSpend = call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", cardId,
                "categoryId", FOOD_CAT,
                "type", "EXPENSE",
                "amount", 300000,
                "transactionDate", "2026-12-01",
                "title", "Dinner"
        ), alice.access());
        assertEquals(201, cardSpend.status());
        String cardTxId = cardSpend.body().get("id").stringValue();

        // Transfer 200,000 from Bank to Credit Card
        Reply transfer = call("POST", "/transfers", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "fromWalletId", bankId,
                "toWalletId", cardId,
                "amount", 200000,
                "transferDate", "2026-12-01",
                "note", "Pay off card"
        ), alice.access());
        assertEquals(201, transfer.status(), transfer.toString());

        // Insufficient transfer rejected with 422
        assertEquals(422, call("POST", "/transfers", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "fromWalletId", bankId,
                "toWalletId", cardId,
                "amount", 5000000,
                "transferDate", "2026-12-01"
        ), alice.access()).status());

        // Verify Net Worth: Bank = 1,300,000, Card = -100,000 -> VND = 1,200,000; USD = 100.50
        Reply overview = call("GET", "/wallets", null, alice.access());
        assertEquals("1200000.00", overview.body().get("netWorthByCurrency").get("VND").stringValue());
        assertEquals("100.50", overview.body().get("netWorthByCurrency").get("USD").stringValue());

        // 3. Soft delete & 7s Undo restores transaction
        Reply deleted = call("DELETE", "/transactions/" + cardTxId, null, alice.access());
        assertEquals(200, deleted.status());
        assertTrue(deleted.body().get("deleted").booleanValue());
        Reply undone = call("POST", "/transactions/" + cardTxId + "/undo", null, alice.access());
        assertEquals(200, undone.status(), undone.toString());
        assertFalse(undone.body().get("deleted").booleanValue());

        // Simulate expired undo window (> 7s)
        call("DELETE", "/transactions/" + cardTxId, null, alice.access());
        jdbc.update("update personal_transactions set deleted_at = now() - interval '15 seconds', undo_expires_at = now() - interval '8 seconds' where id = ?",
                UUID.fromString(cardTxId));
        assertEquals(409, call("POST", "/transactions/" + cardTxId + "/undo", null, alice.access()).status());

        // 4. GROUP_MOVEMENT link to a MEMBERS group expense & duplicate prevention
        Reply grp = call("POST", "/groups", Map.of(
                "name", "Trip", "currencyCode", "VND", "guestMemberNames", List.of("Guest")
        ), alice.access());
        String groupId = grp.body().get("id").stringValue();
        String aliceMemberId = grp.body().get("members").get(0).get("id").stringValue();
        String guestId = grp.body().get("members").get(1).get("id").stringValue();

        Reply grpExp = call("POST", "/groups/" + groupId + "/expenses", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "categoryId", FOOD_CAT,
                "paidByMemberId", aliceMemberId,
                "title", "Hotel",
                "amount", 400000,
                "expenseDate", "2026-12-01",
                "fundingSource", "MEMBERS",
                "splitMode", "EQUAL",
                "splits", List.of(Map.of("memberId", aliceMemberId), Map.of("memberId", guestId))
        ), alice.access());
        String grpExpId = grpExp.body().get("id").stringValue();

        Reply linked = call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", bankId,
                "type", "EXPENSE",
                "scope", "GROUP_MOVEMENT",
                "amount", 400000,
                "transactionDate", "2026-12-01",
                "groupExpenseId", grpExpId
        ), alice.access());
        assertEquals(201, linked.status(), linked.toString());
        assertEquals("GROUP_MOVEMENT", linked.body().get("scope").stringValue());

        // Duplicate link from another requestId rejected with 409
        assertEquals(409, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", bankId,
                "type", "EXPENSE",
                "scope", "GROUP_MOVEMENT",
                "amount", 400000,
                "transactionDate", "2026-12-01",
                "groupExpenseId", grpExpId
        ), alice.access()).status());
    }
}
