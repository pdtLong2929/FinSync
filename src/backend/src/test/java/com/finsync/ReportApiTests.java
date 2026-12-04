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
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ReportApiTests {

    @Value("${local.server.port}") int port;
    @Autowired ObjectMapper json;

    private final HttpClient http = HttpClient.newHttpClient();
    private static final String PASSWORD = "Demo-Password-123";
    private static final String FOOD_CAT = "11111111-1111-4111-8111-111111111101";
    private static final String SALARY_CAT = "22222222-2222-4222-8222-222222222201";

    record Reply(int status, JsonNode body) {}
    record BinaryReply(int status, String contentType, String contentDisposition, byte[] body) {}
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

    private BinaryReply callBytes(String path, String access) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + path))
                .header("Authorization", "Bearer " + access)
                .GET();
        var res = http.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
        return new BinaryReply(
                res.statusCode(),
                res.headers().firstValue("Content-Type").orElse(""),
                res.headers().firstValue("Content-Disposition").orElse(""),
                res.body()
        );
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
    void personalReportsExcludeGroupMovementSeparateCurrenciesHandleZeroMomAndExportPdfExcel() throws Exception {
        Account alice = account("AliceReport");

        String vndWalletId = call("POST", "/wallets", Map.of(
                "name", "Bank VND", "type", "BANK", "currencyCode", "VND", "openingBalance", 5000000
        ), alice.access()).body().get("id").stringValue();

        String usdWalletId = call("POST", "/wallets", Map.of(
                "name", "Cash USD", "type", "CASH", "currencyCode", "USD", "openingBalance", 200.00
        ), alice.access()).body().get("id").stringValue();

        // Previous month (2026-11): only VND expense 200,000 (income = 0 -> incomeGrowthPercent MUST be null in 2026-12)
        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", vndWalletId,
                "categoryId", FOOD_CAT,
                "type", "EXPENSE",
                "amount", 200000,
                "transactionDate", "2026-11-15",
                "title", "Nov Lunch"
        ), alice.access()).status());

        // Current month (2026-12): VND income 1,000,000, VND expense 300,000, USD expense 50.00
        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", vndWalletId,
                "categoryId", SALARY_CAT,
                "type", "INCOME",
                "amount", 1000000,
                "transactionDate", "2026-12-01",
                "title", "Salary"
        ), alice.access()).status());

        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", vndWalletId,
                "categoryId", FOOD_CAT,
                "type", "EXPENSE",
                "amount", 300000,
                "transactionDate", "2026-12-02",
                "title", "Dec Dinner"
        ), alice.access()).status());

        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", usdWalletId,
                "categoryId", FOOD_CAT,
                "type", "EXPENSE",
                "amount", 50.00,
                "transactionDate", "2026-12-02",
                "title", "USD Snack"
        ), alice.access()).status());

        // Soft-deleted expense must be excluded
        Reply deleted = call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", vndWalletId,
                "categoryId", FOOD_CAT,
                "type", "EXPENSE",
                "amount", 999000,
                "transactionDate", "2026-12-02",
                "title", "Deleted"
        ), alice.access());
        assertEquals(200, call("DELETE", "/transactions/" + deleted.body().get("id").stringValue(), null, alice.access()).status());

        // GROUP_MOVEMENT must be excluded from personal cashflow and MoM reports
        Reply grp = call("POST", "/groups", Map.of(
                "name", "Trip", "currencyCode", "VND", "guestMemberNames", List.of("Bob")
        ), alice.access());
        String groupId = grp.body().get("id").stringValue();
        String aliceMemberId = grp.body().get("members").get(0).get("id").stringValue();
        String bobMemberId = grp.body().get("members").get(1).get("id").stringValue();
        Reply grpExp = call("POST", "/groups/" + groupId + "/expenses", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "categoryId", FOOD_CAT,
                "paidByMemberId", aliceMemberId,
                "title", "Group Meal",
                "amount", 400000,
                "expenseDate", "2026-12-02",
                "fundingSource", "MEMBERS",
                "splitMode", "EQUAL",
                "splits", List.of(Map.of("memberId", aliceMemberId), Map.of("memberId", bobMemberId))
        ), alice.access());
        assertEquals(201, call("POST", "/transactions", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "walletId", vndWalletId,
                "type", "EXPENSE",
                "scope", "GROUP_MOVEMENT",
                "amount", 400000,
                "transactionDate", "2026-12-02",
                "groupExpenseId", grpExp.body().get("id").stringValue()
        ), alice.access()).status());

        // 1. Personal Cashflow separates VND & USD cleanly
        Reply cashflow = call("GET", "/reports/personal/cashflow?fromDate=2026-12-01&toDate=2026-12-31", null, alice.access());
        assertEquals(200, cashflow.status(), cashflow.toString());
        JsonNode vnd = cashflow.body().get("currencies").get(0);
        JsonNode usd = cashflow.body().get("currencies").get(1);
        assertEquals("VND", vnd.get("currencyCode").stringValue());
        assertEquals("1000000.00", vnd.get("totalIncome").stringValue());
        assertEquals("300000.00", vnd.get("totalExpense").stringValue());
        assertEquals("700000.00", vnd.get("netCashflow").stringValue());
        assertEquals("USD", usd.get("currencyCode").stringValue());
        assertEquals("50.00", usd.get("totalExpense").stringValue());

        // Empty range returns 0 totals cleanly
        Reply empty = call("GET", "/reports/personal/cashflow?fromDate=2025-01-01&toDate=2025-01-31&currencyCode=VND", null, alice.access());
        assertEquals(200, empty.status());
        assertEquals("0.00", empty.body().get("currencies").get(0).get("totalExpense").stringValue());

        // 2. MoM Comparison: incomeGrowthPercent is JSON null when Nov income = 0; expenseGrowthPercent = 50.00
        Reply mom = call("GET", "/reports/personal/mom?month=2026-12&currencyCode=VND", null, alice.access());
        assertEquals(200, mom.status(), mom.toString());
        assertTrue(mom.body().get("incomeGrowthPercent").isNull());
        assertEquals("50.00", mom.body().get("expenseGrowthPercent").stringValue());
        assertEquals("100000.00", mom.body().get("expenseDelta").stringValue());

        // 3. Export Personal PDF and EXCEL
        BinaryReply personalPdf = callBytes("/reports/personal/export?fromDate=2026-12-01&toDate=2026-12-31&format=PDF", alice.access());
        assertEquals(200, personalPdf.status());
        assertEquals("application/pdf", personalPdf.contentType());
        assertTrue(personalPdf.contentDisposition().contains(".pdf"));
        assertTrue(new String(personalPdf.body(), 0, 8, StandardCharsets.US_ASCII).startsWith("%PDF-1.4"));

        BinaryReply personalXlsx = callBytes("/reports/personal/export?fromDate=2026-12-01&toDate=2026-12-31&format=EXCEL", alice.access());
        assertEquals(200, personalXlsx.status());
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", personalXlsx.contentType());
        assertTrue(personalXlsx.contentDisposition().contains(".xlsx"));
        assertEquals('P', (char) personalXlsx.body()[0]);
        assertEquals('K', (char) personalXlsx.body()[1]);
    }

    @Test
    void groupSummaryCombinesMembersAndFundExpensesAndExportsPdfExcel() throws Exception {
        Account alice = account("AliceGrpRpt");
        Account outsider = account("Outsider");

        Reply grp = call("POST", "/groups", Map.of(
                "name", "Da Nang Trip", "currencyCode", "VND", "guestMemberNames", List.of("Bob")
        ), alice.access());
        assertEquals(201, grp.status());
        String groupId = grp.body().get("id").stringValue();
        String aliceMemberId = grp.body().get("members").get(0).get("id").stringValue();
        String bobMemberId = grp.body().get("members").get(1).get("id").stringValue();

        // Fund contribution 500,000 + refund 100,000
        assertEquals(201, call("POST", "/groups/" + groupId + "/fund/entries", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "type", "CONTRIBUTION",
                "memberId", aliceMemberId,
                "amount", 500000,
                "entryDate", "2026-12-01"
        ), alice.access()).status());

        assertEquals(201, call("POST", "/groups/" + groupId + "/fund/entries", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "type", "REFUND",
                "memberId", aliceMemberId,
                "amount", 100000,
                "entryDate", "2026-12-01"
        ), alice.access()).status());

        // MEMBERS expense 400,000 + GROUP_FUND expense 250,000
        assertEquals(201, call("POST", "/groups/" + groupId + "/expenses", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "categoryId", FOOD_CAT,
                "paidByMemberId", aliceMemberId,
                "title", "Hotel",
                "amount", 400000,
                "expenseDate", "2026-12-02",
                "fundingSource", "MEMBERS",
                "splitMode", "EQUAL",
                "splits", List.of(Map.of("memberId", aliceMemberId), Map.of("memberId", bobMemberId))
        ), alice.access()).status());

        assertEquals(201, call("POST", "/groups/" + groupId + "/expenses", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "categoryId", FOOD_CAT,
                "title", "Shuttle",
                "amount", 250000,
                "expenseDate", "2026-12-02",
                "fundingSource", "GROUP_FUND",
                "splitMode", "EQUAL",
                "splits", List.of(Map.of("memberId", aliceMemberId), Map.of("memberId", bobMemberId))
        ), alice.access()).status());

        // Settlement 50,000 from Bob to Alice
        assertEquals(201, call("POST", "/groups/" + groupId + "/settlements", Map.of(
                "requestId", UUID.randomUUID().toString(),
                "payerMemberId", bobMemberId,
                "receiverMemberId", aliceMemberId,
                "amount", 50000,
                "settlementDate", "2026-12-03"
        ), alice.access()).status());

        // Non-member rejected with 403
        assertEquals(403, call("GET", "/reports/groups/" + groupId + "/summary", null, outsider.access()).status());

        Reply summary = call("GET", "/reports/groups/" + groupId + "/summary", null, alice.access());
        assertEquals(200, summary.status(), summary.toString());
        assertEquals("650000.00", summary.body().get("totalExpenses").stringValue());
        assertEquals("400000.00", summary.body().get("membersFundedTotal").stringValue());
        assertEquals("250000.00", summary.body().get("groupFundTotal").stringValue());
        assertEquals("500000.00", summary.body().get("totalFundContributions").stringValue());
        assertEquals("100000.00", summary.body().get("totalFundRefunds").stringValue());
        assertEquals("150000.00", summary.body().get("currentFundBalance").stringValue());
        assertEquals("50000.00", summary.body().get("totalSettlementsRecorded").stringValue());
        assertEquals("325000.00", summary.body().get("byMember").get(0).get("totalShare").stringValue());
        assertEquals("150000.00", summary.body().get("byMember").get(0).get("currentNetBalance").stringValue());
        assertEquals("-150000.00", summary.body().get("byMember").get(1).get("currentNetBalance").stringValue());

        // Export Group PDF & EXCEL
        BinaryReply groupPdf = callBytes("/reports/groups/" + groupId + "/export?format=PDF", alice.access());
        assertEquals(200, groupPdf.status());
        assertTrue(new String(groupPdf.body(), 0, 8, StandardCharsets.US_ASCII).startsWith("%PDF-1.4"));

        BinaryReply groupXlsx = callBytes("/reports/groups/" + groupId + "/export?format=EXCEL", alice.access());
        assertEquals(200, groupXlsx.status());
        assertEquals('P', (char) groupXlsx.body()[0]);
        assertEquals('K', (char) groupXlsx.body()[1]);
    }
}
