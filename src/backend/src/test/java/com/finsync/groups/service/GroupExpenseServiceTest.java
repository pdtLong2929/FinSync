package com.finsync.groups.service;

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
import java.util.UUID;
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
class GroupExpenseServiceTest {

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
            () -> Path.of(System.getProperty("java.io.tmpdir"), "finsync-group-expense-test-receipts").toString());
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

    private long foodCategoryId;
    private long groupId;
    private long ownerMemberId;
    private long regularMemberId;
    private long groupWalletId;

    @BeforeEach
    void setUp() throws Exception {
        jdbcTemplate.execute(
            "TRUNCATE TABLE group_fund_entries, group_expense_splits, group_expenses, "
                + "group_invitations, group_wallets, group_members, groups, personal_transactions, users "
                + "RESTART IDENTITY CASCADE");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "owner@example.invalid", "VND", "Asia/Ho_Chi_Minh", "ACTIVE");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "member@example.invalid", "VND", "Asia/Ho_Chi_Minh", "ACTIVE");

        foodCategoryId = jdbcTemplate.queryForObject(
            "SELECT id FROM categories WHERE name = 'Food' AND type = 'EXPENSE' AND archived_at IS NULL",
            Long.class);

        String groupJson = mockMvc.perform(post("/v1/groups")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Trip\", \"currency\": \"VND\"}")
                .with(user("1")))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        JsonNode groupNode = objectMapper.readTree(groupJson);
        groupId = groupNode.get("id").asLong();
        ownerMemberId = groupNode.get("members").get(0).get("id").asLong();
        groupWalletId = groupNode.get("sharedWallet").get("id").asLong();

        String inviteJson = mockMvc.perform(post("/v1/groups/" + groupId + "/invitations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .with(user("1")))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        String token = objectMapper.readTree(inviteJson).get("token").asText();

        String memberJson = mockMvc.perform(post("/v1/invitations/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\": \"" + token + "\"}")
                .with(user("2")))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
        regularMemberId = objectMapper.readTree(memberJson).get("id").asLong();
    }

    @Test
    void previewsEqualSplitRemainderDeterministicallyAndRecordsIdempotentlyWithoutPersonalSideEffects()
        throws Exception {
        String payload = """
            {
              "categoryId": %d,
              "title": "Dinner",
              "amount": { "amount": "101", "currency": "VND" },
              "expenseDate": "2026-06-10",
              "fundingSource": "MEMBERS",
              "paidByMemberId": %d,
              "splitMode": "EQUAL",
              "splits": [
                { "memberId": %d, "splitOrder": 0 },
                { "memberId": %d, "splitOrder": 1 }
              ]
            }
            """.formatted(foodCategoryId, ownerMemberId, ownerMemberId, regularMemberId);

        mockMvc.perform(post("/v1/groups/" + groupId + "/expenses/preview")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload)
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.allocations", hasSize(2)))
            .andExpect(jsonPath("$.allocations[0].amount.amount").value("51"))
            .andExpect(jsonPath("$.allocations[1].amount.amount").value("50"));

        String key = UUID.randomUUID().toString();
        mockMvc.perform(post("/v1/groups/" + groupId + "/expenses")
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.splits[0].amount.amount").value("51"))
            .andExpect(jsonPath("$.splits[1].amount.amount").value("50"));

        // Retry with same key returns same expense without duplicating
        mockMvc.perform(post("/v1/groups/" + groupId + "/expenses")
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload)
                .with(user("1")))
            .andExpect(status().isCreated());

        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM group_expenses", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM personal_transactions", Integer.class));
    }

    @Test
    void enforcesOwnerOnlyGroupFundAtomicDebitAndRejectsCurrencyMismatchOrOverdraft() throws Exception {
        // Seed 500 VND into shared fund via CONTRIBUTION
        jdbcTemplate.update(
            "INSERT INTO group_fund_entries (group_wallet_id, member_id, recorded_by_member_id, type, amount, entry_date, request_id, request_hash) "
                + "VALUES (?, ?, ?, 'CONTRIBUTION', ?, '2026-06-01', ?, 'seed')",
            groupWalletId, ownerMemberId, ownerMemberId, new BigDecimal("500"), UUID.randomUUID().toString());

        String fundPayload = """
            {
              "categoryId": %d,
              "title": "Shared Supplies",
              "amount": { "amount": "300", "currency": "VND" },
              "expenseDate": "2026-06-11",
              "fundingSource": "GROUP_FUND",
              "splitMode": "PERCENTAGE",
              "splits": [
                { "memberId": %d, "inputValue": "60.00", "splitOrder": 0 },
                { "memberId": %d, "inputValue": "40.00", "splitOrder": 1 }
              ]
            }
            """.formatted(foodCategoryId, ownerMemberId, regularMemberId);

        // Regular member cannot spend from GROUP_FUND
        mockMvc.perform(post("/v1/groups/" + groupId + "/expenses")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(fundPayload)
                .with(user("2")))
            .andExpect(status().isForbidden());

        // Owner can pay from GROUP_FUND; debits fund atomically
        mockMvc.perform(post("/v1/groups/" + groupId + "/expenses")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(fundPayload)
                .with(user("1")))
            .andExpect(status().isCreated());

        mockMvc.perform(get("/v1/groups/" + groupId).with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sharedWallet.balance").value("200"));

        // Overdraft (300 > 200 remaining) is rejected with 409 without partial write
        mockMvc.perform(post("/v1/groups/" + groupId + "/expenses")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(fundPayload)
                .with(user("1")))
            .andExpect(status().isConflict());

        // Currency mismatch (USD vs VND) is rejected with 400
        mockMvc.perform(post("/v1/groups/" + groupId + "/expenses")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId": %d,
                      "title": "USD Expense",
                      "amount": { "amount": "10.00", "currency": "USD" },
                      "expenseDate": "2026-06-11",
                      "fundingSource": "MEMBERS",
                      "paidByMemberId": %d,
                      "splitMode": "EQUAL",
                      "splits": [{ "memberId": %d, "splitOrder": 0 }]
                    }
                    """.formatted(foodCategoryId, ownerMemberId, ownerMemberId))
                .with(user("1")))
            .andExpect(status().isBadRequest());
    }

    @Test
    void exactAndSharesSplitsConserveTotalsAndRejectReusedIdempotencyPayload() throws Exception {
        String exactPayload = """
            {
              "categoryId": %d,
              "title": "Exact split",
              "amount": { "amount": "100", "currency": "VND" },
              "expenseDate": "2026-06-12",
              "fundingSource": "MEMBERS",
              "paidByMemberId": %d,
              "splitMode": "EXACT",
              "splits": [
                { "memberId": %d, "inputValue": "40", "splitOrder": 0 },
                { "memberId": %d, "inputValue": "60", "splitOrder": 1 }
              ]
            }
            """.formatted(foodCategoryId, ownerMemberId, ownerMemberId, regularMemberId);

        String exactKey = UUID.randomUUID().toString();
        mockMvc.perform(post("/v1/groups/" + groupId + "/expenses")
                .header("Idempotency-Key", exactKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(exactPayload)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.splits[0].amount.amount").value("40"))
            .andExpect(jsonPath("$.splits[1].amount.amount").value("60"));

        mockMvc.perform(post("/v1/groups/" + groupId + "/expenses")
                .header("Idempotency-Key", exactKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(exactPayload.replace("\"Exact split\"", "\"Changed title\""))
                .with(user("1")))
            .andExpect(status().isConflict());

        String sharesPayload = """
            {
              "categoryId": %d,
              "title": "Shares split",
              "amount": { "amount": "100", "currency": "VND" },
              "expenseDate": "2026-06-13",
              "fundingSource": "MEMBERS",
              "paidByMemberId": %d,
              "splitMode": "SHARES",
              "splits": [
                { "memberId": %d, "inputValue": "1", "splitOrder": 0 },
                { "memberId": %d, "inputValue": "3", "splitOrder": 1 }
              ]
            }
            """.formatted(foodCategoryId, ownerMemberId, ownerMemberId, regularMemberId);

        mockMvc.perform(post("/v1/groups/" + groupId + "/expenses")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(sharesPayload)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.splits[0].amount.amount").value("25"))
            .andExpect(jsonPath("$.splits[1].amount.amount").value("75"));

        assertEquals(2, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM group_expenses", Integer.class));
        assertEquals(4, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM group_expense_splits", Integer.class));
    }
}
