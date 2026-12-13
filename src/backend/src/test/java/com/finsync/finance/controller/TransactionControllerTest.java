package com.finsync.finance.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
class TransactionControllerTest {

    private static final String EXTERNAL_DATABASE_URL = System.getenv("FINSYNC_TEST_DB_URL");
    private static final PostgreSQLContainer<?> POSTGRES = EXTERNAL_DATABASE_URL == null
        ? new PostgreSQLContainer<>("postgres:16-alpine")
        : null;
    private static final Path RECEIPT_DIRECTORY = createReceiptDirectory();

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        if (POSTGRES != null) {
            POSTGRES.start();
            registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
            registry.add("spring.datasource.username", POSTGRES::getUsername);
            registry.add("spring.datasource.password", POSTGRES::getPassword);
        } else {
            registry.add("spring.datasource.url", () -> EXTERNAL_DATABASE_URL);
            registry.add(
                "spring.datasource.username",
                () -> System.getenv().getOrDefault("FINSYNC_TEST_DB_USERNAME", "postgres"));
            registry.add(
                "spring.datasource.password",
                () -> System.getenv().getOrDefault("FINSYNC_TEST_DB_PASSWORD", ""));
        }
        registry.add("app.attachments.storage-path", RECEIPT_DIRECTORY::toString);
    }

    @AfterAll
    static void stopPostgres() throws Exception {
        if (POSTGRES != null && POSTGRES.isRunning()) {
            POSTGRES.stop();
        }
        try (var files = Files.walk(RECEIPT_DIRECTORY)) {
            files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (Exception exception) {
                    throw new IllegalStateException("Could not clean test receipts.", exception);
                }
            });
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private long expenseCategoryId;
    private long incomeCategoryId;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute(
            "TRUNCATE TABLE transaction_attachments, wallet_transfers, personal_transactions, "
                + "personal_wallets, users RESTART IDENTITY CASCADE");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "transaction-test@example.invalid", "VND", "Asia/Ho_Chi_Minh", "ACTIVE");
        insertWallet(1, 1, "Daily cash", "VND", "1000");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "another-user@example.invalid", "VND", "UTC", "ACTIVE");
        insertWallet(2, 2, "Private wallet", "VND", "0");
        expenseCategoryId = categoryId("EXPENSE");
        incomeCategoryId = categoryId("INCOME");
    }

    @Test
    void retriesReturnTheSameTransactionAndRejectChangedPayloads() throws Exception {
        String request = transactionRequest(1, expenseCategoryId, "25", "2026-01-10", "Groceries");
        String firstResponse = mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey("transaction-create-1"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(request)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.title").value("Groceries"))
            .andReturn()
            .getResponse()
            .getContentAsString();
        String firstId = objectMapper.readTree(firstResponse).get("id").asText();

        mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey("transaction-create-1"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(request)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(firstId));

        mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey("transaction-create-1"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(transactionRequest(1, expenseCategoryId, "26", "2026-01-10", "Groceries"))
                .with(user("1")))
            .andExpect(status().isConflict());

        mockMvc.perform(get("/v1/wallets/1").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balance.amount").value("975"));
    }

    @Test
    void groupMovementsRequireAnAuthorizedMatchingSourceAndStayOutOfPersonalReports() throws Exception {
        insertGroupSources();
        insertWallet(3, 1, "Second wallet", "VND", "0");
        insertWallet(4, 1, "Dollar wallet", "USD", "0");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "non-member@example.invalid", "VND", "UTC", "ACTIVE");
        insertWallet(5, 3, "Non-member wallet", "VND", "0");

        String expenseRequest = groupMovementRequest(
            1, "EXPENSE", "50", "2026-04-01", "Group dinner", "groupExpenseId", 1);
        String expenseResponse = mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey("group-expense-movement"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(expenseRequest)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.scope").value("GROUP_MOVEMENT"))
            .andExpect(jsonPath("$.categoryId").value(nullValue()))
            .andExpect(jsonPath("$.groupExpenseId").value("1"))
            .andReturn()
            .getResponse()
            .getContentAsString();
        String expenseMovementId = objectMapper.readTree(expenseResponse).get("id").asText();

        mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey("group-expense-movement"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(expenseRequest)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(expenseMovementId));

        mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey("duplicate-group-expense-movement"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(groupMovementRequest(
                    3, "EXPENSE", "50", "2026-04-01", "Group dinner", "groupExpenseId", 1))
                .with(user("1")))
            .andExpect(status().isConflict());

        mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey("unauthorized-group-expense-movement"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(groupMovementRequest(
                    2, "EXPENSE", "50", "2026-04-01", "Group dinner", "groupExpenseId", 1))
                .with(user("2")))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey("non-member-group-expense-movement"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(groupMovementRequest(
                    5, "EXPENSE", "50", "2026-04-01", "Group dinner", "groupExpenseId", 1))
                .with(user("3")))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey("mismatched-group-expense-movement"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(groupMovementRequest(
                    1, "EXPENSE", "51", "2026-04-01", "Group dinner", "groupExpenseId", 1))
                .with(user("1")))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey("multiple-group-sources"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(groupMovementRequest(
                    1, "EXPENSE", "50", "2026-04-01", "Group dinner", "groupExpenseId", 1)
                        .replace("\"groupExpenseId\":\"1\"", "\"groupExpenseId\":\"1\",\"settlementId\":\"1\""))
                .with(user("1")))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey("wrong-currency-group-movement"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(groupMovementRequest(
                    4, "EXPENSE", "50", "2026-04-01", "Group dinner", "groupExpenseId", 1)
                        .replace("\"currency\":\"VND\"", "\"currency\":\"USD\""))
                .with(user("1")))
            .andExpect(status().isBadRequest());

        String payerSettlement = createGroupMovement(
            "payer-settlement-movement", 1, "EXPENSE", "20", "2026-04-02", "Settlement paid",
            "settlementId", 1, "1");
        String receiverSettlement = createGroupMovement(
            "receiver-settlement-movement", 2, "INCOME", "20", "2026-04-02", "Settlement received",
            "settlementId", 1, "2");
        String contribution = createGroupMovement(
            "contribution-movement", 1, "EXPENSE", "10", "2026-04-03", "Fund contribution",
            "groupFundEntryId", 1, "1");
        String refund = createGroupMovement(
            "refund-movement", 2, "INCOME", "5", "2026-04-04", "Fund refund",
            "groupFundEntryId", 2, "2");

        mockMvc.perform(get("/v1/transactions/{id}", payerSettlement).with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.settlementId").value("1"));
        mockMvc.perform(get("/v1/transactions/{id}", receiverSettlement).with(user("2")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.type").value("INCOME"));
        mockMvc.perform(get("/v1/transactions/{id}", contribution).with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.groupFundEntryId").value("1"));
        mockMvc.perform(get("/v1/transactions/{id}", refund).with(user("2")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.type").value("INCOME"));
        mockMvc.perform(get("/v1/transactions")
                .param("walletId", "1")
                .param("pageSize", "10")
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(3)))
            .andExpect(jsonPath("$.items[0].scope").value("GROUP_MOVEMENT"))
            .andExpect(jsonPath("$.items[0].categoryId").value(nullValue()));

        mockMvc.perform(delete("/v1/transactions/{id}", expenseMovementId).with(user("1")))
            .andExpect(status().isConflict());
        mockMvc.perform(patch("/v1/transactions/{id}", expenseMovementId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"title":"Edited group movement","version":0}
                    """)
                .with(user("1")))
            .andExpect(status().isConflict());
        mockMvc.perform(get("/v1/overview")
                .param("periodStart", "2026-04-01")
                .param("periodEnd", "2026-04-30")
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.income", hasSize(0)))
            .andExpect(jsonPath("$.spending", hasSize(0)));
        mockMvc.perform(post("/v1/budgets")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"categoryId":%d,"currency":"VND","periodType":"MONTHLY",
                     "periodStart":"2026-04-01","limitAmount":"100"}
                    """.formatted(expenseCategoryId))
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.spentAmount").value("0"));
        mockMvc.perform(get("/v1/wallets/1").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balance.amount").value("920"));
        mockMvc.perform(get("/v1/wallets/2").with(user("2")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balance.amount").value("25"));
        assertEquals(5, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM personal_transactions WHERE scope = 'GROUP_MOVEMENT'",
            Integer.class));
    }

    @Test
    void validatesCurrencyCategoryAndAppliesCombinedKeysetFilters() throws Exception {
        postTransaction("expense-vnd-fraction", 1, expenseCategoryId, "12.50", "2026-06-01", "Invalid");
        postTransaction("expense-zero", 1, expenseCategoryId, "0", "2026-06-01", "Invalid");
        postTransaction("wrong-category", 1, incomeCategoryId, "12", "2026-06-01", "Invalid");

        String dinnerId = createTransaction(
            "food-dinner", 1, expenseCategoryId, "15", "2026-06-01", "Food dinner");
        String lunchId = createTransaction(
            "food-lunch", 1, expenseCategoryId, "10", "2026-06-01", "Food lunch");
        createTransaction("taxi", 1, expenseCategoryId, "8", "2026-06-02", "Taxi");

        var firstPage = mockMvc.perform(get("/v1/transactions")
                .param("q", "food")
                .param("type", "EXPENSE")
                .param("walletId", "1")
                .param("categoryId", Long.toString(expenseCategoryId))
                .param("dateFrom", "2026-06-01")
                .param("dateTo", "2026-06-01")
                .param("amountFrom", "10")
                .param("amountTo", "20")
                .param("pageSize", "1")
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].id").value(lunchId))
            .andExpect(jsonPath("$.page.hasMore").value(true))
            .andReturn()
            .getResponse()
            .getContentAsString();
        String cursor = objectMapper.readTree(firstPage).path("page").path("nextCursor").asText();

        mockMvc.perform(get("/v1/transactions")
                .param("q", "food")
                .param("type", "EXPENSE")
                .param("walletId", "1")
                .param("categoryId", Long.toString(expenseCategoryId))
                .param("dateFrom", "2026-06-01")
                .param("dateTo", "2026-06-01")
                .param("amountFrom", "10")
                .param("amountTo", "20")
                .param("pageSize", "1")
                .param("cursor", cursor)
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].id").value(dinnerId))
            .andExpect(jsonPath("$.page.hasMore").value(false));

        mockMvc.perform(get("/v1/transactions")
                .param("dateFrom", "2026-06-02")
                .param("dateTo", "2026-06-01")
                .with(user("1")))
            .andExpect(status().isBadRequest());
    }

    @Test
    void editsUseOptimisticVersionsAndUndoRestoresTheSameIdentityOnlyOnce() throws Exception {
        String id = createTransaction(
            "edit-and-delete", 1, expenseCategoryId, "100", "2026-02-01", "Initial");

        mockMvc.perform(patch("/v1/transactions/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"title":"Updated","amount":{"amount":"90","currency":"VND"},"version":0}
                    """)
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.title").value("Updated"))
            .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(patch("/v1/transactions/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"title":"Stale","version":0}
                    """)
                .with(user("1")))
            .andExpect(status().isConflict());

        mockMvc.perform(delete("/v1/transactions/{id}", id).with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.transactionId").value(id))
            .andExpect(jsonPath("$.undoExpiresAt").isNotEmpty());
        mockMvc.perform(get("/v1/transactions").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(0)));

        mockMvc.perform(post("/v1/transactions/{id}/restore", id).with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id));
        mockMvc.perform(post("/v1/transactions/{id}/restore", id).with(user("1")))
            .andExpect(status().isConflict());

        String expiredId = createTransaction(
            "expired-undo", 1, expenseCategoryId, "10", "2026-02-02", "Expired");
        mockMvc.perform(delete("/v1/transactions/{id}", expiredId).with(user("1")))
            .andExpect(status().isOk());
        jdbcTemplate.update(
            "UPDATE personal_transactions "
                + "SET deleted_at = NOW() - INTERVAL '10 seconds', "
                + "undo_expires_at = NOW() - INTERVAL '3 seconds' WHERE id = ?",
            Long.parseLong(expiredId));
        mockMvc.perform(post("/v1/transactions/{id}/restore", expiredId).with(user("1")))
            .andExpect(status().isConflict());
    }

    @Test
    void receiptAccessRequiresOwnerAndValidatesTheImageBeforeSaving() throws Exception {
        String transactionId = createTransaction(
            "receipt-transaction", 1, expenseCategoryId, "10", "2026-03-01", "Receipt");
        byte[] png = {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a,
            0x00, 0x00, 0x00, 0x0d, 0x49, 0x48, 0x44, 0x52
        };
        MockMultipartFile file = new MockMultipartFile("file", "receipt.png", "image/png", png);
        String uploadResponse = mockMvc.perform(multipart(
                    "/v1/transactions/{id}/attachments", transactionId)
                .file(file)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.contentType").value("image/png"))
            .andExpect(jsonPath("$.downloadToken").isNotEmpty())
            .andReturn()
            .getResponse()
            .getContentAsString();
        JsonNode attachment = objectMapper.readTree(uploadResponse);
        String attachmentId = attachment.get("id").asText();
        String accessToken = attachment.get("downloadToken").asText();

        mockMvc.perform(get(
                    "/v1/transactions/{transactionId}/attachments/{attachmentId}",
                    transactionId, attachmentId)
                .header("X-Receipt-Access-Token", accessToken)
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(result -> assertEquals(
                "image/png",
                result.getResponse().getContentType()));

        mockMvc.perform(get(
                    "/v1/transactions/{transactionId}/attachments/{attachmentId}",
                    transactionId, attachmentId)
                .header("X-Receipt-Access-Token", accessToken)
                .with(user("2")))
            .andExpect(status().isNotFound());

        MockMultipartFile invalidFile = new MockMultipartFile(
            "file", "receipt.txt", "text/plain", "not an image".getBytes());
        mockMvc.perform(multipart(
                    "/v1/transactions/{id}/attachments", transactionId)
                .file(invalidFile)
                .with(user("1")))
            .andExpect(status().isBadRequest());

        assertEquals(
            1,
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM transaction_attachments WHERE transaction_id = ?",
                Integer.class,
                Long.parseLong(transactionId)));
    }

    private String createTransaction(
        String key,
        long walletId,
        long categoryId,
        String amount,
        String date,
        String title
    ) throws Exception {
        return mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey(key))
                .contentType(MediaType.APPLICATION_JSON)
                .content(transactionRequest(walletId, categoryId, amount, date, title))
                .with(user("1")))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString()
            .transform(response -> {
                try {
                    return objectMapper.readTree(response).get("id").asText();
                } catch (Exception exception) {
                    throw new IllegalStateException(exception);
                }
            });
    }

    private void postTransaction(
        String key,
        long walletId,
        long categoryId,
        String amount,
        String date,
        String title
    ) throws Exception {
        mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey(key))
                .contentType(MediaType.APPLICATION_JSON)
                .content(transactionRequest(walletId, categoryId, amount, date, title))
                .with(user("1")))
            .andExpect(status().isBadRequest());
    }

    private String transactionRequest(
        long walletId,
        long categoryId,
        String amount,
        String date,
        String title
    ) {
        return """
            {"walletId":"%d","categoryId":"%d","type":"EXPENSE","scope":"PERSONAL",
             "amount":{"amount":"%s","currency":"VND"},"transactionDate":"%s",
             "title":"%s","note":null}
            """.formatted(walletId, categoryId, amount, date, title);
    }

    private String groupMovementRequest(
        long walletId,
        String type,
        String amount,
        String date,
        String title,
        String sourceField,
        long sourceId
    ) {
        return """
            {"walletId":"%d","categoryId":null,"type":"%s","scope":"GROUP_MOVEMENT",
             "%s":"%d","amount":{"amount":"%s","currency":"VND"},
             "transactionDate":"%s","title":"%s","note":null}
            """.formatted(walletId, type, sourceField, sourceId, amount, date, title);
    }

    private String createGroupMovement(
        String key,
        long walletId,
        String type,
        String amount,
        String date,
        String title,
        String sourceField,
        long sourceId,
        String userId
    ) throws Exception {
        String response = mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", requestKey(key))
                .contentType(MediaType.APPLICATION_JSON)
                .content(groupMovementRequest(walletId, type, amount, date, title, sourceField, sourceId))
                .with(user(userId)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        return objectMapper.readTree(response).get("id").asText();
    }

    private void insertGroupSources() {
        jdbcTemplate.update(
            "INSERT INTO groups (id, name, currency_code) VALUES (1, 'Trip', 'VND')");
        jdbcTemplate.update(
            "INSERT INTO group_members "
                + "(id, group_id, user_id, display_name, role, status, member_order) "
                + "VALUES (1, 1, 1, 'Owner', 'OWNER', 'ACTIVE', 0), "
                + "(2, 1, 2, 'Member', 'MEMBER', 'ACTIVE', 1)");
        jdbcTemplate.update(
            "INSERT INTO group_wallets (id, group_id, name) VALUES (1, 1, 'Shared fund')");
        jdbcTemplate.update(
            "INSERT INTO group_expenses "
                + "(id, group_id, category_id, created_by_member_id, paid_by_member_id, title, amount, "
                + "expense_date, funding_source, split_mode, request_id, request_hash) "
                + "VALUES (1, 1, ?, 1, 1, 'Group dinner', 50, '2026-04-01', "
                + "'MEMBERS', 'EQUAL', 'group-expense-request', 'group-expense-hash')",
            expenseCategoryId);
        jdbcTemplate.update(
            "INSERT INTO settlements "
                + "(id, group_id, payer_member_id, receiver_member_id, recorded_by_member_id, amount, "
                + "settlement_date, request_id, request_hash) "
                + "VALUES (1, 1, 1, 2, 1, 20, '2026-04-02', "
                + "'settlement-request', 'settlement-hash')");
        jdbcTemplate.update(
            "INSERT INTO group_fund_entries "
                + "(id, group_wallet_id, member_id, recorded_by_member_id, type, amount, entry_date, "
                + "request_id, request_hash) "
                + "VALUES (1, 1, 1, 1, 'CONTRIBUTION', 10, '2026-04-03', "
                + "'contribution-request', 'contribution-hash'), "
                + "(2, 1, 2, 1, 'REFUND', 5, '2026-04-04', 'refund-request', 'refund-hash')");
    }

    private long categoryId(String type) {
        return jdbcTemplate.queryForObject(
            "SELECT id FROM categories WHERE type = ? AND archived_at IS NULL ORDER BY id LIMIT 1",
            Long.class,
            type);
    }

    private void insertWallet(long id, long userId, String name, String currency, String openingBalance) {
        jdbcTemplate.update(
            "INSERT INTO personal_wallets "
                + "(id, user_id, name, type, currency_code, opening_balance) VALUES (?, ?, ?, 'CASH', ?, ?)",
            id, userId, name, currency, new BigDecimal(openingBalance));
    }

    private static Path createReceiptDirectory() {
        try {
            return Files.createTempDirectory("finsync-receipt-tests-");
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static String requestKey(String value) {
        return UUID.nameUUIDFromBytes(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
    }
}
