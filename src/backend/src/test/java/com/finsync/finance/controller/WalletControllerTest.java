package com.finsync.finance.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterAll;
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
class WalletControllerTest {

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
            () -> Path.of(System.getProperty("java.io.tmpdir"), "finsync-wallet-test-receipts").toString());
    }

    @AfterAll
    static void stopPostgres() {
        if (POSTGRES != null && POSTGRES.isRunning()) {
            POSTGRES.stop();
        }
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
            "TRUNCATE TABLE wallet_transfers, personal_transactions, personal_wallets, users "
                + "RESTART IDENTITY CASCADE");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "wallet-test@example.invalid", "VND", "Asia/Ho_Chi_Minh", "ACTIVE");
    }

    @Test
    void overviewSeparatesCurrencyAndIncludesArchivedWalletsAndLedgerEffects() throws Exception {
        insertWallet(1, "Daily cash", "CASH", "VND", "100");
        insertWallet(2, "Savings", "BANK", "VND", "50");
        insertWallet(3, "Old card", "CREDIT_CARD", "USD", "2.50");
        jdbcTemplate.update("UPDATE personal_wallets SET archived_at = NOW() WHERE id = 3");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "another-user@example.invalid", "VND", "UTC", "ACTIVE");
        insertWallet(4, 2, "Foreign wallet", "BANK", "VND", "999");
        insertTransaction(1, "INCOME", "25");
        insertTransaction(1, "EXPENSE", "5");
        insertTransfer(1, 2, "10");

        mockMvc.perform(get("/v1/overview").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balancesByCurrency.VND.amount").value("170"))
            .andExpect(jsonPath("$.balancesByCurrency.VND.currency").value("VND"))
            .andExpect(jsonPath("$.balancesByCurrency.USD.amount").value("2.50"))
            .andExpect(jsonPath("$.balancesByCurrency.USD.currency").value("USD"))
            .andExpect(jsonPath("$.income[0].amount").value("25"))
            .andExpect(jsonPath("$.spending[0].amount").value("5"));
    }

    @Test
    void walletListHidesArchivedByDefaultAndSupportsExplicitInclusion() throws Exception {
        insertWallet(1, "Cash", "CASH", "VND", "0");
        insertWallet(2, "Archived cash", "CASH", "VND", "0");
        jdbcTemplate.update("UPDATE personal_wallets SET archived_at = NOW() WHERE id = 2");

        mockMvc.perform(get("/v1/wallets").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(1)));
        mockMvc.perform(get("/v1/wallets").param("includeArchived", "true").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(2)));
    }

    @Test
    void walletCrudValidatesAmountsAndKeepsOwnershipScoped() throws Exception {
        mockMvc.perform(post("/v1/wallets").with(user("1"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Wallet","type":"CASH","currency":"VND",
                     "openingBalance":{"amount":"12","currency":"VND"}}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.balance.amount").value("12"))
            .andExpect(jsonPath("$.currency").value("VND"))
            .andExpect(jsonPath("$.version").value(0));

        mockMvc.perform(post("/v1/wallets").with(user("1"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Fractional VND","type":"CASH","currency":"VND",
                     "openingBalance":{"amount":"12.50","currency":"VND"}}
                    """))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/v1/wallets").with(user("1"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Negative cash","type":"CASH","currency":"VND",
                     "openingBalance":{"amount":"-1","currency":"VND"}}
                    """))
            .andExpect(status().isBadRequest());

        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "another-user@example.invalid", "VND", "UTC", "ACTIVE");
        insertWallet(100, 2, "Another user's wallet", "BANK", "VND", "0");
        mockMvc.perform(get("/v1/wallets/100").with(user("1")))
            .andExpect(status().isNotFound());

        mockMvc.perform(patch("/v1/wallets/1").with(user("1"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Renamed","version":0}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Renamed"))
            .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(post("/v1/wallets/1/archive").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.archived").value(true));
        mockMvc.perform(post("/v1/wallets/1/restore").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.archived").value(false));

        mockMvc.perform(post("/v1/wallets").with(user("1"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Credit card","type":"CREDIT_CARD","currency":"USD",
                     "openingBalance":{"amount":"-10.25","currency":"USD"}}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.balance.amount").value("-10.25"));
    }

    @Test
    void registrationAndLoginIssueBearerTokensForProtectedWalletApi() throws Exception {
        String request = """
            {"email":"new-user@example.invalid","password":"correct-horse-battery"}
            """;
        String registrationResponse = mockMvc.perform(post("/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andReturn()
            .getResponse()
            .getContentAsString();
        String registrationToken = objectMapper.readTree(registrationResponse)
            .get("accessToken")
            .asText();

        assertThatPasswordIsHashed("new-user@example.invalid");
        mockMvc.perform(get("/v1/wallets").header("Authorization", "Bearer " + registrationToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(0)));

        mockMvc.perform(post("/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"NEW-USER@example.invalid","password":"correct-horse-battery"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void protectedWalletApiRejectsAnonymousRequestsAndLoginRejectsWrongPassword() throws Exception {
        mockMvc.perform(get("/v1/wallets"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"known-user@example.invalid","password":"correct-horse-battery"}
                    """))
            .andExpect(status().isCreated());
        mockMvc.perform(post("/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"known-user@example.invalid","password":"wrong-password"}
                    """))
            .andExpect(status().isUnauthorized());

        String oversizedUtf8Password = "é".repeat(37);
        mockMvc.perform(post("/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"email\":\"known-user@example.invalid\",\"password\":\""
                        + oversizedUtf8Password + "\"}"))
            .andExpect(status().isUnauthorized());
    }

    private void assertThatPasswordIsHashed(String email) {
        String passwordHash = jdbcTemplate.queryForObject(
            "SELECT password_hash FROM users WHERE email = ?",
            String.class,
            email);
        org.junit.jupiter.api.Assertions.assertNotEquals("correct-horse-battery", passwordHash);
        org.junit.jupiter.api.Assertions.assertTrue(passwordHash.startsWith("$2a$"));
    }

    private void insertWallet(long id, String name, String type, String currency, String openingBalance) {
        insertWallet(id, 1, name, type, currency, openingBalance);
    }

    private void insertWallet(
        long id,
        long userId,
        String name,
        String type,
        String currency,
        String openingBalance
    ) {
        jdbcTemplate.update(
            "INSERT INTO personal_wallets "
                + "(id, user_id, name, type, currency_code, opening_balance) VALUES (?, ?, ?, ?, ?, ?)",
            id, userId, name, type, currency, new BigDecimal(openingBalance));
    }

    private void insertTransaction(long walletId, String type, String amount) {
        Long categoryId = jdbcTemplate.queryForObject(
            "SELECT id FROM categories WHERE type = ? AND archived_at IS NULL ORDER BY id LIMIT 1",
            Long.class,
            type);
        jdbcTemplate.update(
            "INSERT INTO personal_transactions "
                + "(wallet_id, category_id, type, scope, amount, transaction_date, title, "
                + "request_id, request_hash) VALUES (?, ?, ?, 'PERSONAL', ?, ?, ?, ?, ?)",
            walletId,
            categoryId,
            type,
            new BigDecimal(amount),
            LocalDate.now(),
            "Wallet test " + type,
            "wallet-test-" + walletId + "-" + type,
            "wallet-test-hash-" + walletId + "-" + type);
    }

    private void insertTransfer(long fromWalletId, long toWalletId, String amount) {
        jdbcTemplate.update(
            "INSERT INTO wallet_transfers "
                + "(from_wallet_id, to_wallet_id, amount, transfer_date, request_id, request_hash) "
                + "VALUES (?, ?, ?, ?, ?, ?)",
            fromWalletId, toWalletId, new BigDecimal(amount), LocalDate.now(),
            "transfer-" + fromWalletId + "-" + toWalletId, "test-hash");
    }
}
