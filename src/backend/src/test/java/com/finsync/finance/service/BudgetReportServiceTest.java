package com.finsync.finance.service;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
class BudgetReportServiceTest {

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
            () -> Path.of(System.getProperty("java.io.tmpdir"), "finsync-budget-report-test-receipts").toString());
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

    @SpyBean
    private NotificationService notificationService;

    private long foodCategoryId;
    private long transportCategoryId;
    private long salaryCategoryId;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute(
            "TRUNCATE TABLE notifications, budgets, transaction_attachments, wallet_transfers, "
                + "personal_transactions, personal_wallets, users RESTART IDENTITY CASCADE");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "budget-test@example.invalid", "VND", "Asia/Ho_Chi_Minh", "ACTIVE");
        insertWallet(1, "Daily cash", "VND", "10000");
        insertWallet(1, "USD wallet", "USD", "500");

        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "other-budget-user@example.invalid", "VND", "America/Los_Angeles", "ACTIVE");
        insertWallet(2, "Other user wallet", "VND", "5000");

        foodCategoryId = categoryIdByName("Food", "EXPENSE");
        transportCategoryId = categoryIdByName("Transport", "EXPENSE");
        salaryCategoryId = categoryIdByName("Salary", "INCOME");
    }

    @Test
    void normalizesWeeklyMondaySundayAndMonthlyBoundariesInAccountTimezone() throws Exception {
        // Wednesday 2026-06-10 should normalize to Mon 2026-06-08 .. Sun 2026-06-14
        mockMvc.perform(post("/v1/budgets")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId": %d,
                      "currency": "VND",
                      "periodType": "WEEKLY",
                      "periodStart": "2026-06-10",
                      "limitAmount": 1000
                    }
                    """.formatted(foodCategoryId))
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.periodStart").value("2026-06-08"))
            .andExpect(jsonPath("$.periodEnd").value("2026-06-14"));

        // 2026-02-15 should normalize to 2026-02-01 .. 2026-02-28
        mockMvc.perform(post("/v1/budgets")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId": %d,
                      "currency": "VND",
                      "periodType": "MONTHLY",
                      "periodStart": "2026-02-15",
                      "limitAmount": 5000
                    }
                    """.formatted(foodCategoryId))
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.periodStart").value("2026-02-01"))
            .andExpect(jsonPath("$.periodEnd").value("2026-02-28"));

        // Null periodStart resolves using the user's account time zone
        LocalDate laToday = LocalDate.now(ZoneId.of("America/Los_Angeles"));
        LocalDate expectedLaMonday = laToday.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        mockMvc.perform(post("/v1/budgets")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId": %d,
                      "currency": "VND",
                      "periodType": "WEEKLY",
                      "limitAmount": 1000
                    }
                    """.formatted(foodCategoryId))
                .with(user("2")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.periodStart").value(expectedLaMonday.toString()))
            .andExpect(jsonPath("$.periodEnd").value(expectedLaMonday.plusDays(6).toString()));
    }

    @Test
    void enforcesBudgetUniquenessPerOwnerCategoryCurrencyPeriodTypeAndStart() throws Exception {
        String body = """
            {
              "categoryId": %d,
              "currency": "VND",
              "periodType": "MONTHLY",
              "periodStart": "2026-06-15",
              "limitAmount": 2000
            }
            """.formatted(foodCategoryId);

        String created = mockMvc.perform(post("/v1/budgets")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        long budgetId = objectMapper.readTree(created).get("id").asLong();

        // Duplicate on another day in the same month conflicts (409)
        mockMvc.perform(post("/v1/budgets")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId": %d,
                      "currency": "VND",
                      "periodType": "MONTHLY",
                      "periodStart": "2026-06-01",
                      "limitAmount": 3000
                    }
                    """.formatted(foodCategoryId))
                .with(user("1")))
            .andExpect(status().isConflict());

        // Weekly budget for the same category/currency is allowed alongside monthly
        mockMvc.perform(post("/v1/budgets")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId": %d,
                      "currency": "VND",
                      "periodType": "WEEKLY",
                      "periodStart": "2026-06-08",
                      "limitAmount": 500
                    }
                    """.formatted(foodCategoryId))
                .with(user("1")))
            .andExpect(status().isCreated());

        // Update & delete work cleanly, and after deletion the scope can be created again
        mockMvc.perform(patch("/v1/budgets/" + budgetId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"limitAmount\": 2500}")
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.limitAmount").value("2500"));

        mockMvc.perform(delete("/v1/budgets/" + budgetId).with(user("1")))
            .andExpect(status().isNoContent());

        mockMvc.perform(post("/v1/budgets")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(user("1")))
            .andExpect(status().isCreated());
    }

    @Test
    void deduplicatesThresholdNotificationsAndExcludesDeletedOrNonPersonalExpenses() throws Exception {
        String budgetJson = mockMvc.perform(post("/v1/budgets")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId": %d,
                      "currency": "VND",
                      "periodType": "MONTHLY",
                      "periodStart": "2026-07-01",
                      "limitAmount": 1000
                    }
                    """.formatted(foodCategoryId))
                .with(user("1")))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        long budgetId = objectMapper.readTree(budgetJson).get("id").asLong();

        // Unrelated income, USD expense, and soft-deleted expense must NOT affect VND Food budget
        postTransaction(1, salaryCategoryId, "INCOME", "VND", "5000", "2026-07-02", "Salary");
        postTransaction(2, foodCategoryId, "EXPENSE", "USD", "50", "2026-07-02", "USD Lunch");
        String deletedTxId = postTransaction(1, foodCategoryId, "EXPENSE", "VND", "900", "2026-07-02", "Mistake");
        mockMvc.perform(delete("/v1/transactions/" + deletedTxId).with(user("1")))
            .andExpect(status().isOk());

        // 800 VND -> crosses 80% threshold once
        postTransaction(1, foodCategoryId, "EXPENSE", "VND", "800", "2026-07-05", "Groceries");
        // +100 VND (900 -> 90%) -> must NOT fire duplicate 80% notification
        postTransaction(1, foodCategoryId, "EXPENSE", "VND", "100", "2026-07-06", "Snacks");
        // +300 VND (1200 -> 120%) -> crosses 100% threshold once, percentage > 100%
        postTransaction(1, foodCategoryId, "EXPENSE", "VND", "300", "2026-07-07", "Dinner");
        // +100 VND (1300 -> 130%) -> must NOT fire duplicate 100% notification
        postTransaction(1, foodCategoryId, "EXPENSE", "VND", "100", "2026-07-08", "Coffee");

        mockMvc.perform(get("/v1/budgets").param("currency", "VND").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].spentAmount").value("1300"))
            .andExpect(jsonPath("$.items[0].remainingAmount").value("-300"))
            .andExpect(jsonPath("$.items[0].percentage").value(130.0));

        mockMvc.perform(get("/v1/budgets/" + budgetId + "/transactions").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(4)));

        Integer notifCount80 = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM notifications WHERE user_id = 1 AND budget_id = ? AND type = 'BUDGET_80'",
            Integer.class, budgetId);
        Integer notifCount100 = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM notifications WHERE user_id = 1 AND budget_id = ? AND type = 'BUDGET_100'",
            Integer.class, budgetId);
        assertEquals(1, notifCount80);
        assertEquals(1, notifCount100);

        verify(notificationService, times(1)).notifyBudgetThreshold(
            eq(1L), eq(budgetId), anyString(), eq("VND"), eq(80), any(), any(), any());
        verify(notificationService, times(1)).notifyBudgetThreshold(
            eq(1L), eq(budgetId), anyString(), eq("VND"), eq(100), any(), any(), any());
    }

    @Test
    void reportsAndDrillDownAreConsistentAndLeaveZeroBaselineGrowthUndefined() throws Exception {
        postTransaction(1, foodCategoryId, "EXPENSE", "VND", "300", "2026-08-03", "Lunch 1");
        postTransaction(1, foodCategoryId, "EXPENSE", "VND", "200", "2026-08-10", "Lunch 2");
        postTransaction(1, transportCategoryId, "EXPENSE", "VND", "150", "2026-08-11", "Taxi");
        postTransaction(1, salaryCategoryId, "INCOME", "VND", "4000", "2026-08-01", "August pay");

        // Zero previous period (2026-07-01..2026-07-31) -> growthPercent must be null
        mockMvc.perform(get("/v1/reports/compare")
                .param("currency", "VND")
                .param("from", "2026-08-01")
                .param("to", "2026-08-31")
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.current").value("650"))
            .andExpect(jsonPath("$.previous").value("0"))
            .andExpect(jsonPath("$.growthPercent").value(nullValue()));

        // Category report totals match drill-down sum for Food (500)
        mockMvc.perform(get("/v1/reports/categories")
                .param("currency", "VND")
                .param("from", "2026-08-01")
                .param("to", "2026-08-31")
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(2)))
            .andExpect(jsonPath("$.items[0].categoryId").value(foodCategoryId))
            .andExpect(jsonPath("$.items[0].total").value("500"))
            .andExpect(jsonPath("$.items[1].categoryId").value(transportCategoryId))
            .andExpect(jsonPath("$.items[1].total").value("150"));

        String drillDownJson = mockMvc.perform(get("/v1/reports/drilldown")
                .param("currency", "VND")
                .param("from", "2026-08-01")
                .param("to", "2026-08-31")
                .param("categoryId", String.valueOf(foodCategoryId))
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(2)))
            .andReturn()
            .getResponse()
            .getContentAsString();
        JsonNode items = objectMapper.readTree(drillDownJson).get("items");
        BigDecimal drillDownSum = BigDecimal.ZERO;
        for (JsonNode item : items) {
            drillDownSum = drillDownSum.add(new BigDecimal(item.get("amount").get("amount").asText()));
        }
        assertEquals(new BigDecimal("500"), drillDownSum);

        // Trend report returns monthly income and expense
        mockMvc.perform(get("/v1/reports/trend")
                .param("currency", "VND")
                .param("from", "2026-08-01")
                .param("to", "2026-08-31")
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].month").value("2026-08"))
            .andExpect(jsonPath("$.items[0].income").value("4000"))
            .andExpect(jsonPath("$.items[0].expense").value("650"));

        // Invalid range (from > to) returns 400 Bad Request
        mockMvc.perform(get("/v1/reports/categories")
                .param("currency", "VND")
                .param("from", "2026-08-31")
                .param("to", "2026-08-01")
                .with(user("1")))
            .andExpect(status().isBadRequest());
    }

    private String postTransaction(
        long walletId,
        long categoryId,
        String type,
        String currency,
        String amount,
        String date,
        String title
    ) throws Exception {
        String response = mockMvc.perform(post("/v1/transactions")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "walletId": %d,
                      "categoryId": %d,
                      "type": "%s",
                      "scope": "PERSONAL",
                      "amount": { "amount": "%s", "currency": "%s" },
                      "transactionDate": "%s",
                      "title": "%s"
                    }
                    """.formatted(walletId, categoryId, type, amount, currency, date, title))
                .with(user("1")))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        return objectMapper.readTree(response).get("id").asText();
    }

    private void insertWallet(long userId, String name, String currency, String openingBalance) {
        jdbcTemplate.update(
            "INSERT INTO personal_wallets (user_id, name, type, currency_code, opening_balance) VALUES (?, ?, 'CASH', ?, ?)",
            userId, name, currency, new BigDecimal(openingBalance));
    }

    private long categoryIdByName(String name, String type) {
        Long id = jdbcTemplate.queryForObject(
            "SELECT id FROM categories WHERE name = ? AND type = ? AND archived_at IS NULL",
            Long.class, name, type);
        if (id == null) {
            throw new IllegalStateException("Missing category " + name);
        }
        return id;
    }
}
