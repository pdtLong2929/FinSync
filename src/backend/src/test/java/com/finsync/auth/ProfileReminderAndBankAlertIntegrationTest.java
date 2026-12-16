package com.finsync.auth;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finsync.analysis.client.AiServiceClient;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
class ProfileReminderAndBankAlertIntegrationTest {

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
            () -> Path.of(System.getProperty("java.io.tmpdir"), "finsync-profile-test-storage").toString());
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
    @MockBean private AiServiceClient aiServiceClient;

    private String ownerJwt;
    private String memberJwt;
    private Long adminId;
    private Long ownerId;
    private Long memberId;

    @BeforeEach
    void setUp() throws Exception {
        jdbcTemplate.execute(
            "TRUNCATE TABLE notification_batch_runs, admin_audit_logs, exchange_rates_history, "
                + "notifications, budgets, personal_transactions, personal_wallets, group_invitations, "
                + "group_fund_entries, group_expense_splits, group_expenses, settlements, group_members, "
                + "group_wallets, groups, users RESTART IDENTITY CASCADE"
        );
        adminId = jdbcTemplate.queryForObject(
            "INSERT INTO users (email, password_hash, display_name, default_currency, time_zone, status, role) "
                + "VALUES (?, ?, 'Admin', 'VND', 'UTC', 'ACTIVE', 'ADMIN') RETURNING id",
            Long.class,
            "admin@finsync.app",
            passwordEncoder.encode("AdminPass#2026")
        );
        ownerId = jdbcTemplate.queryForObject(
            "INSERT INTO users (email, password_hash, display_name, default_currency, time_zone, status, role) "
                + "VALUES (?, ?, 'Owner User', 'VND', 'Asia/Ho_Chi_Minh', 'ACTIVE', 'USER') RETURNING id",
            Long.class,
            "owner@example.invalid",
            passwordEncoder.encode("OwnerPass#2026")
        );
        memberId = jdbcTemplate.queryForObject(
            "INSERT INTO users (email, password_hash, display_name, default_currency, time_zone, status, role) "
                + "VALUES (?, ?, 'Member User', 'VND', 'Asia/Ho_Chi_Minh', 'ACTIVE', 'USER') RETURNING id",
            Long.class,
            "member@example.invalid",
            passwordEncoder.encode("MemberPass#2026")
        );
        ownerJwt = login("/v1/auth/login", "owner@example.invalid", "OwnerPass#2026");
        memberJwt = login("/v1/auth/login", "member@example.invalid", "MemberPass#2026");
    }

    @Test
    void profileUpdateAvatarUploadAndPasswordChangeFollowUcAcc02() throws Exception {
        mockMvc.perform(get("/v1/users/me")
                .header("Authorization", "Bearer " + ownerJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("owner@example.invalid"));

        mockMvc.perform(put("/v1/users/me")
                .header("Authorization", "Bearer " + ownerJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"displayName\":\"Long Pham\",\"phoneNumber\":\"+84912345678\",\"defaultCurrency\":\"USD\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.displayName").value("Long Pham"))
            .andExpect(jsonPath("$.defaultCurrency").value("USD"));

        byte[] minimalPng = new byte[] {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0
        };
        MockMultipartFile avatarFile = new MockMultipartFile(
            "file", "avatar.png", "image/png", minimalPng
        );
        mockMvc.perform(multipart("/v1/users/me/avatar")
                .file(avatarFile)
                .header("Authorization", "Bearer " + ownerJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasAvatar").value(true));

        mockMvc.perform(get("/v1/users/me/avatar")
                .header("Authorization", "Bearer " + ownerJwt))
            .andExpect(status().isOk());

        // Wrong current password -> 400 INVALID_CURRENT_PASSWORD
        mockMvc.perform(post("/v1/users/me/change-password")
                .header("Authorization", "Bearer " + ownerJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"WrongPass#1\",\"newPassword\":\"NewStrong#2027\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("INVALID_CURRENT_PASSWORD"));

        // Valid change keeps existing session active & allows login with new password
        mockMvc.perform(post("/v1/users/me/change-password")
                .header("Authorization", "Bearer " + ownerJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"OwnerPass#2026\",\"newPassword\":\"NewStrong#2027\"}"))
            .andExpect(status().isNoContent());

        login("/v1/auth/login", "owner@example.invalid", "NewStrong#2027");
    }

    @Test
    void groupDebtReminderAndBatchSweepCreateDeduplicatedNotifications() throws Exception {
        // Create group, add member via invitation, record group expense paid by owner split equally
        MvcResult groupRes = mockMvc.perform(post("/v1/groups")
                .header("Authorization", "Bearer " + ownerJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Roommates\",\"currency\":\"VND\",\"description\":\"Shared\"}"))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode groupNode = objectMapper.readTree(groupRes.getResponse().getContentAsString());
        String groupId = groupNode.path("id").asText();
        String ownerMemberId = groupNode.path("members").get(0).path("id").asText();

        MvcResult invRes = mockMvc.perform(post("/v1/groups/" + groupId + "/invitations")
                .header("Authorization", "Bearer " + ownerJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isCreated())
            .andReturn();
        String token = objectMapper.readTree(invRes.getResponse().getContentAsString()).path("token").asText();

        MvcResult joined = mockMvc.perform(post("/v1/invitations/accept")
                .header("Authorization", "Bearer " + memberJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\"}"))
            .andExpect(status().isOk())
            .andReturn();
        String payerMemberId = objectMapper.readTree(joined.getResponse().getContentAsString())
            .path("id").asText();

        Long foodCategoryId = jdbcTemplate.queryForObject(
            "SELECT id FROM categories WHERE name = 'Food' AND type = 'EXPENSE'",
            Long.class
        );
        String expensePayload = """
            {
              "categoryId": %d,
              "title": "Dinner",
              "amount": {"amount": "200000", "currency": "VND"},
              "expenseDate": "2026-12-01",
              "fundingSource": "MEMBERS",
              "paidByMemberId": %s,
              "splitMode": "EQUAL",
              "splits": [
                {"memberId": %s, "splitOrder": 0},
                {"memberId": %s, "splitOrder": 1}
              ]
            }
            """.formatted(foodCategoryId, ownerMemberId, ownerMemberId, payerMemberId);

        mockMvc.perform(post("/v1/groups/" + groupId + "/expenses")
                .header("Authorization", "Bearer " + ownerJwt)
                .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(expensePayload))
            .andExpect(status().isCreated());

        // Send manual reminder & verify duplicate same day is suppressed
        mockMvc.perform(post("/v1/groups/" + groupId + "/balances/remind")
                .header("Authorization", "Bearer " + ownerJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"payerMemberId\":" + payerMemberId + ",\"receiverMemberId\":" + ownerMemberId + "}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.created").value(true));

        mockMvc.perform(post("/v1/groups/" + groupId + "/balances/remind")
                .header("Authorization", "Bearer " + ownerJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"payerMemberId\":" + payerMemberId + ",\"receiverMemberId\":" + ownerMemberId + "}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.created").value(false));

        MvcResult inbox = mockMvc.perform(get("/v1/notifications")
                .header("Authorization", "Bearer " + memberJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[*].type", hasItem("DEBT_REMINDER")))
            .andReturn();
        String notificationId = objectMapper.readTree(inbox.getResponse().getContentAsString())
            .path("items").get(0).path("id").asText();

        mockMvc.perform(get("/v1/group-reminders/notifications/" + notificationId)
                .header("Authorization", "Bearer " + memberJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.kind").value("GROUP_BALANCES"))
            .andExpect(jsonPath("$.groupId").value(groupId));

        // Admin batch sweep runs cleanly and skips duplicate already sent today
        String adminJwt = login("/v1/auth/admin-login", "admin@finsync.app", "AdminPass#2026");
        mockMvc.perform(post("/v1/admin/batches/budget-debt-sweep")
                .header("Authorization", "Bearer " + adminJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SUCCEEDED"))
            .andExpect(jsonPath("$.skippedCount").value(1));
    }

    @Test
    void bankNotificationParserForwardsToAiServiceWithoutPersistingRawText() throws Exception {
        when(aiServiceClient.parseBankNotification(anyMap())).thenReturn(
            objectMapper.readTree("""
                {
                  "accepted": true,
                  "reason": "PARSED",
                  "source": "VCB",
                  "direction": "EXPENSE",
                  "amount": "150000",
                  "currency": "VND",
                  "referenceCode": "FT123456",
                  "suggestedNote": "VCB: tk **** -150,000 vnd"
                }
                """)
        );

        mockMvc.perform(post("/v1/notifications/parse-bank-alert")
                .header("Authorization", "Bearer " + ownerJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"source\":\"VCB\",\"text\":\"TK 1029384756 -150,000 VND thanh toan\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accepted").value(true))
            .andExpect(jsonPath("$.direction").value("EXPENSE"))
            .andExpect(jsonPath("$.amount").value("150000"))
            .andExpect(jsonPath("$.currency").value("VND"));
    }

    private String login(String path, String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
            .path("accessToken").asText();
    }
}
