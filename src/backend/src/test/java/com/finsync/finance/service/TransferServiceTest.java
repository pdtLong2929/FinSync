package com.finsync.finance.service;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
class TransferServiceTest {

    private static final String EXTERNAL_DATABASE_URL = System.getenv("FINSYNC_TEST_DB_URL");
    private static final PostgreSQLContainer<?> POSTGRES = EXTERNAL_DATABASE_URL == null
        ? new PostgreSQLContainer<>("postgres:16-alpine")
        : null;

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
        registry.add(
            "app.attachments.storage-path",
            () -> Path.of(System.getProperty("java.io.tmpdir"), "finsync-transfer-test-receipts").toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute(
            "TRUNCATE TABLE transaction_attachments, wallet_transfers, personal_transactions, "
                + "personal_wallets, users RESTART IDENTITY CASCADE");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "transfer-test@example.invalid", "VND", "Asia/Ho_Chi_Minh", "ACTIVE");
        insertWallet(1, "Source", "VND", "100");
        insertWallet(1, "Destination", "VND", "25");
        insertWallet(1, "USD wallet", "USD", "50");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "other-transfer-test@example.invalid", "VND", "UTC", "ACTIVE");
        insertWallet(2, "Other user's wallet", "VND", "100");
    }

    @Test
    void previewsWithoutWritingAndConfirmationPreservesNetWorthAndExcludesCashFlow() throws Exception {
        String request = transferRequest(1, 2, "30", "100", "25");

        mockMvc.perform(post("/v1/transfers/preview")
                .contentType(MediaType.APPLICATION_JSON)
                .content(transferPreviewRequest(1, 2, "30"))
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sourceBalanceBefore.amount").value("100"))
            .andExpect(jsonPath("$.sourceBalanceAfter.amount").value("70"))
            .andExpect(jsonPath("$.destinationBalanceBefore.amount").value("25"))
            .andExpect(jsonPath("$.destinationBalanceAfter.amount").value("55"))
            .andExpect(jsonPath("$.canConfirm").value(true));
        assertEquals(0, transferCount());

        String response = mockMvc.perform(post("/v1/transfers")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(request)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.fromWalletId").value("1"))
            .andExpect(jsonPath("$.toWalletId").value("2"))
            .andExpect(jsonPath("$.amount.amount").value("30"))
            .andReturn()
            .getResponse()
            .getContentAsString();
        JsonNode transfer = objectMapper.readTree(response);

        mockMvc.perform(get("/v1/wallets/1").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balance.amount").value("70"));
        mockMvc.perform(get("/v1/wallets/2").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balance.amount").value("55"));
        mockMvc.perform(get("/v1/overview").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balancesByCurrency.VND.amount").value("125"))
            .andExpect(jsonPath("$.income", hasSize(0)))
            .andExpect(jsonPath("$.spending", hasSize(0)));
        mockMvc.perform(get("/v1/transfers").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].id").value(transfer.get("id").asText()));
    }

    @Test
    void rejectsInvalidWalletPairsAndInsufficientFundsWithoutPartialWrites() throws Exception {
        String key = UUID.randomUUID().toString();
        mockMvc.perform(post("/v1/transfers")
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(transferRequest(1, 1, "10", "100", "100"))
                .with(user("1")))
            .andExpect(status().isBadRequest());
        mockMvc.perform(post("/v1/transfers")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(transferRequest(1, 4, "10", "100", "100"))
                .with(user("1")))
            .andExpect(status().isNotFound());
        mockMvc.perform(post("/v1/transfers")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(transferRequest(1, 3, "10", "100", "50"))
                .with(user("1")))
            .andExpect(status().isBadRequest());
        mockMvc.perform(post("/v1/transfers")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(transferRequest(1, 2, "101", "100", "25"))
                .with(user("1")))
            .andExpect(status().isConflict());
        jdbcTemplate.update("UPDATE personal_wallets SET archived_at = NOW() WHERE id = 2");
        mockMvc.perform(post("/v1/transfers")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(transferRequest(1, 2, "10", "100", "25"))
                .with(user("1")))
            .andExpect(status().isBadRequest());

        assertEquals(0, transferCount());
        mockMvc.perform(get("/v1/wallets/1").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balance.amount").value("100"));
        mockMvc.perform(get("/v1/wallets/2").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balance.amount").value("25"));
    }

    @Test
    void stalePreviewIsRejectedAndSamePayloadRetriesReturnOneTransfer() throws Exception {
        String key = UUID.randomUUID().toString();
        String request = transferRequest(1, 2, "30", "100", "25");
        mockMvc.perform(post("/v1/transfers")
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(request)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNotEmpty());
        String firstId = transferIdByRequest("1:" + key);
        mockMvc.perform(post("/v1/transfers")
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(request)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(firstId));

        mockMvc.perform(post("/v1/transfers")
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(transferRequest(1, 2, "20", "100", "25"))
                .with(user("1")))
            .andExpect(status().isConflict());
        assertEquals(1, transferCount());

        String staleKey = UUID.randomUUID().toString();
        jdbcTemplate.update(
            "INSERT INTO personal_transactions "
                + "(wallet_id, category_id, type, scope, amount, transaction_date, title, "
                + "request_id, request_hash) "
                + "VALUES (1, 5, 'EXPENSE', 'PERSONAL', 10, ?, 'Concurrent expense', ?, ?)",
            LocalDate.now(), "transfer-test-expense", "transfer-test-hash");
        mockMvc.perform(post("/v1/transfers")
                .header("Idempotency-Key", staleKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(transferRequest(1, 2, "10", "100", "25"))
                .with(user("1")))
            .andExpect(status().isConflict());
        assertEquals(1, transferCount());
    }

    private String transferPreviewRequest(long fromWalletId, long toWalletId, String amount) {
        return """
            {"fromWalletId":%d,"toWalletId":%d,"amount":{"amount":"%s","currency":"VND"},"transferDate":"%s"}
            """.formatted(fromWalletId, toWalletId, amount, LocalDate.now());
    }

    private String transferRequest(
        long fromWalletId,
        long toWalletId,
        String amount,
        String sourceBalance,
        String destinationBalance
    ) {
        return """
            {
              "fromWalletId":%d,
              "toWalletId":%d,
              "amount":{"amount":"%s","currency":"VND"},
              "transferDate":"%s",
              "expectedSourceBalance":{"amount":"%s","currency":"VND"},
              "expectedDestinationBalance":{"amount":"%s","currency":"VND"}
            }
            """.formatted(
            fromWalletId, toWalletId, amount, LocalDate.now(), sourceBalance, destinationBalance);
    }

    private void insertWallet(long userId, String name, String currency, String openingBalance) {
        jdbcTemplate.update(
            "INSERT INTO personal_wallets (user_id, name, type, currency_code, opening_balance) "
                + "VALUES (?, ?, 'CASH', ?, ?)",
            userId, name, currency, new BigDecimal(openingBalance));
    }

    private int transferCount() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM wallet_transfers", Integer.class);
    }

    private String transferIdByRequest(String requestId) {
        return jdbcTemplate.queryForObject(
            "SELECT id::text FROM wallet_transfers WHERE request_id = ?", String.class, requestId);
    }
}
