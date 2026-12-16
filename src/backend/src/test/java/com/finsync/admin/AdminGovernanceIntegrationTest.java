package com.finsync.admin;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
class AdminGovernanceIntegrationTest {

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
            () -> Path.of(System.getProperty("java.io.tmpdir"), "finsync-admin-test-storage").toString());
    }

    @AfterAll
    static void stopPostgres() {
        if (POSTGRES != null && POSTGRES.isRunning()) {
            POSTGRES.stop();
        }
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private Long adminId;
    private Long userId;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute(
            "TRUNCATE TABLE notification_batch_runs, admin_audit_logs, exchange_rates_history, "
                + "notifications, budgets, personal_transactions, personal_wallets, group_invitations, "
                + "group_fund_entries, group_expense_splits, group_expenses, settlements, group_members, "
                + "group_wallets, groups, users RESTART IDENTITY CASCADE"
        );
        jdbcTemplate.execute(
            "DELETE FROM categories WHERE name NOT IN ('Salary','Investment','Gift','Other income',"
                + "'Food','Transport','Housing','Utilities','Health','Shopping','Travel','Other expense')"
        );
        String adminHash = passwordEncoder.encode("AdminPass#2026");
        String userHash = passwordEncoder.encode("UserPass#2026");
        adminId = jdbcTemplate.queryForObject(
            "INSERT INTO users (email, password_hash, display_name, default_currency, time_zone, status, role) "
                + "VALUES (?, ?, ?, 'VND', 'UTC', 'ACTIVE', 'ADMIN') RETURNING id",
            Long.class,
            "admin@finsync.app", adminHash, "Super Admin"
        );
        userId = jdbcTemplate.queryForObject(
            "INSERT INTO users (email, password_hash, display_name, default_currency, time_zone, status, role) "
                + "VALUES (?, ?, ?, 'VND', 'UTC', 'ACTIVE', 'USER') RETURNING id",
            Long.class,
            "alice@example.invalid", userHash, "Alice Nguyen"
        );
        jdbcTemplate.update(
            "INSERT INTO exchange_rates_history (base_currency, quote_currency, rate, created_at) VALUES ('VND', 'USD', 25450, ?)",
            java.sql.Timestamp.from(Instant.now())
        );
    }

    @Test
    void enforcesRoleAdminAndRateLimitAndImmediateLockRevocation() throws Exception {
        // 1. Regular user blocked from admin-login with 403 INSUFFICIENT_PRIVILEGES
        mockMvc.perform(post("/v1/auth/admin-login")
                .header("X-Forwarded-For", "198.51.100.10")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"alice@example.invalid\",\"password\":\"UserPass#2026\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("INSUFFICIENT_PRIVILEGES"));

        // 2. 5 invalid attempts from distinct IP trigger 429 rate limit
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/v1/auth/admin-login")
                    .header("X-Forwarded-For", "198.51.100.99")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"admin@finsync.app\",\"password\":\"WrongPassword#1\"}"))
                .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/v1/auth/admin-login")
                .header("X-Forwarded-For", "198.51.100.99")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@finsync.app\",\"password\":\"AdminPass#2026\"}"))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.error").value("RATE_LIMIT_LOCKED"));

        // 3. Regular user login and admin login
        String userJwt = extractToken(mockMvc.perform(post("/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"alice@example.invalid\",\"password\":\"UserPass#2026\"}"))
            .andExpect(status().isOk())
            .andReturn());

        String adminJwt = extractToken(mockMvc.perform(post("/v1/auth/admin-login")
                .header("X-Forwarded-For", "198.51.100.20")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@finsync.app\",\"password\":\"AdminPass#2026\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("ADMIN"))
            .andReturn());

        // 4. Regular user cannot hit /v1/admin/users
        mockMvc.perform(get("/v1/admin/users")
                .header("Authorization", "Bearer " + userJwt))
            .andExpect(status().isForbidden());

        // 5. Admin cannot self-lock or use < 10 char reason
        mockMvc.perform(patch("/v1/admin/users/" + adminId + "/status")
                .header("Authorization", "Bearer " + adminJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"LOCKED\",\"reason\":\"Attempting self lock\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("SELF_LOCK_FORBIDDEN"));

        mockMvc.perform(patch("/v1/admin/users/" + userId + "/status")
                .header("Authorization", "Bearer " + adminJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"LOCKED\",\"reason\":\"too short\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("INVALID_LOCK_REASON"));

        // 6. Admin locks regular user -> active JWT immediately revoked & login rejected with 403 ACCOUNT_LOCKED
        mockMvc.perform(patch("/v1/admin/users/" + userId + "/status")
                .header("Authorization", "Bearer " + adminJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"LOCKED\",\"reason\":\"Repeated debt settlement evasion across groups\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("LOCKED"));

        mockMvc.perform(get("/v1/wallets")
                .header("Authorization", "Bearer " + userJwt))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("ACCOUNT_LOCKED"));

        mockMvc.perform(post("/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"alice@example.invalid\",\"password\":\"UserPass#2026\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("ACCOUNT_LOCKED"));

        // 7. Unlock restores login; audit log recorded
        mockMvc.perform(patch("/v1/admin/users/" + userId + "/status")
                .header("Authorization", "Bearer " + adminJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ACTIVE\",\"reason\":\"Resolved dispute\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/v1/admin/audit-logs")
                .header("Authorization", "Bearer " + adminJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[*].action", hasItem("USER_LOCKED")))
            .andExpect(jsonPath("$.content[*].action", hasItem("USER_UNLOCKED")));
    }

    @Test
    void managesTaxonomiesExchangeRateAndProtectsReferencedCategories() throws Exception {
        String adminJwt = extractToken(mockMvc.perform(post("/v1/auth/admin-login")
                .header("X-Forwarded-For", "198.51.100.30")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@finsync.app\",\"password\":\"AdminPass#2026\"}"))
            .andExpect(status().isOk())
            .andReturn());

        // Create category and verify duplicate rejected with 409
        MvcResult createdResult = mockMvc.perform(post("/v1/admin/categories")
                .header("Authorization", "Bearer " + adminJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Electricity\",\"type\":\"EXPENSE\",\"iconKey\":\"bolt\",\"colorKey\":\"amber\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Electricity"))
            .andReturn();
        String categoryId = objectMapper.readTree(createdResult.getResponse().getContentAsString()).path("id").asText();

        mockMvc.perform(post("/v1/admin/categories")
                .header("Authorization", "Bearer " + adminJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"electricity\",\"type\":\"EXPENSE\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("DUPLICATE_CATEGORY"));

        // Link a transaction to that category -> hard delete blocked with CATEGORY_IN_USE
        Long walletId = jdbcTemplate.queryForObject(
            "INSERT INTO personal_wallets (user_id, name, type, currency_code, opening_balance) "
                + "VALUES (?, 'Cash', 'CASH', 'VND', 500000) RETURNING id",
            Long.class,
            userId
        );
        jdbcTemplate.update(
            "INSERT INTO personal_transactions (wallet_id, category_id, type, scope, amount, transaction_date, title, request_id, request_hash) "
                + "VALUES (?, ?, 'EXPENSE', 'PERSONAL', 100000, '2026-12-01', 'Power bill', 'req-cat-1', 'hash-cat-1')",
            walletId,
            Long.parseLong(categoryId)
        );

        mockMvc.perform(delete("/v1/admin/categories/" + categoryId)
                .header("Authorization", "Bearer " + adminJwt))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("CATEGORY_IN_USE"))
            .andExpect(jsonPath("$.usageCount").value(greaterThanOrEqualTo(1)));

        mockMvc.perform(post("/v1/admin/categories/" + categoryId + "/archive")
                .header("Authorization", "Bearer " + adminJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.archived").value(true));

        // Update exchange rate & overview check
        mockMvc.perform(put("/v1/admin/exchange-rate")
                .header("Authorization", "Bearer " + adminJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rate\":25500}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rate").value(25500));

        mockMvc.perform(get("/v1/admin/overview")
                .header("Authorization", "Bearer " + adminJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalUsers").value(2))
            .andExpect(jsonPath("$.usdToVndRate").value(25500))
            .andExpect(jsonPath("$.systemHealth").value(containsString("OPERATIONAL")));
    }

    private String extractToken(MvcResult result) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.path("accessToken").asText();
    }
}
