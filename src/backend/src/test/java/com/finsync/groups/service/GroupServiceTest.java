package com.finsync.groups.service;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
class GroupServiceTest {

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
            () -> Path.of(System.getProperty("java.io.tmpdir"), "finsync-group-test-receipts").toString());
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
            "TRUNCATE TABLE group_invitations, group_wallets, group_members, groups, users "
                + "RESTART IDENTITY CASCADE");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "owner@example.invalid", "VND", "Asia/Ho_Chi_Minh", "ACTIVE");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "member@example.invalid", "VND", "Asia/Ho_Chi_Minh", "ACTIVE");
        jdbcTemplate.update(
            "INSERT INTO users (email, default_currency, time_zone, status) VALUES (?, ?, ?, ?)",
            "outsider@example.invalid", "VND", "UTC", "ACTIVE");
    }

    @Test
    void createsGroupWithSingleOwnerAndZeroSharedWalletAtomically() throws Exception {
        String response = mockMvc.perform(post("/v1/groups")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Da Nang Trip",
                      "currency": "VND",
                      "description": "Weekend expenses"
                    }
                    """)
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Da Nang Trip"))
            .andExpect(jsonPath("$.currency").value("VND"))
            .andExpect(jsonPath("$.currentUserRole").value("OWNER"))
            .andExpect(jsonPath("$.sharedWallet.balance").value("0"))
            .andExpect(jsonPath("$.members", hasSize(1)))
            .andExpect(jsonPath("$.members[0].role").value("OWNER"))
            .andReturn()
            .getResponse()
            .getContentAsString();

        String groupId = objectMapper.readTree(response).get("id").asText();

        // Outsider cannot view the group
        mockMvc.perform(get("/v1/groups/" + groupId).with(user("3")))
            .andExpect(status().isForbidden());
    }

    @Test
    void supportsGuestMemberTargetedInvitationAcceptanceAndRejectsExpiredOrRevoked() throws Exception {
        String groupJson = mockMvc.perform(post("/v1/groups")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Housemates\", \"currency\": \"USD\"}")
                .with(user("1")))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        String groupId = objectMapper.readTree(groupJson).get("id").asText();

        // Owner adds a guest member
        String guestJson = mockMvc.perform(post("/v1/groups/" + groupId + "/members")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"displayName\": \"Alex Guest\"}")
                .with(user("1")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.isGuest").value(true))
            .andReturn()
            .getResponse()
            .getContentAsString();
        long guestMemberId = objectMapper.readTree(guestJson).get("id").asLong();

        // Regular non-member cannot create invitations
        mockMvc.perform(post("/v1/groups/" + groupId + "/invitations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .with(user("2")))
            .andExpect(status().isForbidden());

        // Owner creates targeted invitation for guest
        String inviteJson = mockMvc.perform(post("/v1/groups/" + groupId + "/invitations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"targetMemberId\": " + guestMemberId + ", \"maxUses\": 1}")
                .with(user("1")))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        String rawToken = objectMapper.readTree(inviteJson).get("token").asText();

        // User 2 accepts invitation and claims guest identity (same member ID)
        mockMvc.perform(post("/v1/invitations/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\": \"" + rawToken + "\"}")
                .with(user("2")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(String.valueOf(guestMemberId)))
            .andExpect(jsonPath("$.isGuest").value(false));

        // Reusing single-use token by user 3 fails
        mockMvc.perform(post("/v1/invitations/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\": \"" + rawToken + "\"}")
                .with(user("3")))
            .andExpect(status().isConflict());

        // Revoked invitation cannot be accepted
        String inv2Json = mockMvc.perform(post("/v1/groups/" + groupId + "/invitations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .with(user("1")))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        JsonNode inv2 = objectMapper.readTree(inv2Json);
        mockMvc.perform(post("/v1/groups/" + groupId + "/invitations/" + inv2.get("id").asText() + "/revoke")
                .with(user("1")))
            .andExpect(status().isNoContent());
        mockMvc.perform(post("/v1/invitations/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\": \"" + inv2.get("token").asText() + "\"}")
                .with(user("3")))
            .andExpect(status().isConflict());

        // Expired invitation cannot be accepted
        String expiredJson = mockMvc.perform(post("/v1/groups/" + groupId + "/invitations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"expiresAt\": \"" + Instant.now().plusSeconds(60) + "\"}")
                .with(user("1")))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        JsonNode expNode = objectMapper.readTree(expiredJson);
        jdbcTemplate.update(
            "UPDATE group_invitations SET expires_at = created_at + INTERVAL '1 second' WHERE id = ?",
            expNode.get("id").asLong());
        Thread.sleep(1100);
        mockMvc.perform(post("/v1/invitations/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\": \"" + expNode.get("token").asText() + "\"}")
                .with(user("3")))
            .andExpect(status().isConflict());

        assertEquals(2, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM group_members WHERE group_id = ? AND status = 'ACTIVE'",
            Integer.class, Long.parseLong(groupId)));
    }

    @Test
    void enforcesRoleAuthorizationAndArchiveReadOnlyRules() throws Exception {
        String groupJson = mockMvc.perform(post("/v1/groups")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Office Lunch\", \"currency\": \"VND\"}")
                .with(user("1")))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        JsonNode groupNode = objectMapper.readTree(groupJson);
        String groupId = groupNode.get("id").asText();
        String ownerMemberId = groupNode.get("members").get(0).get("id").asText();

        // Owner cannot leave without transferring ownership
        mockMvc.perform(post("/v1/groups/" + groupId + "/members/" + ownerMemberId + "/leave")
                .with(user("1")))
            .andExpect(status().isConflict());

        // Archive makes group read-only for new members, then restore re-enables
        mockMvc.perform(post("/v1/groups/" + groupId + "/archive").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.archived").value(true));

        mockMvc.perform(post("/v1/groups/" + groupId + "/members")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"displayName\": \"Blocked\"}")
                .with(user("1")))
            .andExpect(status().isConflict());

        mockMvc.perform(get("/v1/groups/" + groupId).with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.archived").value(true));

        mockMvc.perform(post("/v1/groups/" + groupId + "/restore").with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.archived").value(false));

        mockMvc.perform(patch("/v1/groups/" + groupId + "/members/" + ownerMemberId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"displayName\": \"Lead Owner\"}")
                .with(user("1")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.displayName").value("Lead Owner"));
    }
}
