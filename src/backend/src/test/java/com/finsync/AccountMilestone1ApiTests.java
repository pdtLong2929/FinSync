package com.finsync;

import com.finsync.service.PasswordResetNotifier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AccountMilestone1ApiTests {

    @Value("${local.server.port}") int port;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean PasswordResetNotifier resetNotifier;

    private final HttpClient http = HttpClient.newHttpClient();
    private static final String PASSWORD = "Demo-Password-123";

    record Reply(int status, JsonNode body) {}
    record SessionTokens(UUID userId, String email, String access, String refresh) {}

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

    private SessionTokens registerAndLogin(String deviceLabel) throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        var created = call("POST", "/auth/register",
                Map.of("email", email, "password", PASSWORD, "displayName", "M1 User"), null);
        assertEquals(201, created.status(), created.toString());
        var login = call("POST", "/auth/login",
                Map.of("email", email, "password", PASSWORD, "deviceLabel", deviceLabel), null);
        assertEquals(200, login.status(), login.toString());
        return new SessionTokens(
                UUID.fromString(created.body().get("id").stringValue()),
                email,
                login.body().get("accessToken").stringValue(),
                login.body().get("refreshToken").stringValue()
        );
    }

    @Test
    void sessionListingSelectiveRevokeAndLogoutAllWork() throws Exception {
        var s1 = registerAndLogin("Pixel 8");
        var s2Login = call("POST", "/auth/login",
                Map.of("email", s1.email(), "password", PASSWORD, "deviceLabel", "Tablet"), null);
        assertEquals(200, s2Login.status());
        String access2 = s2Login.body().get("accessToken").stringValue();

        Reply list = call("GET", "/auth/sessions", null, s1.access());
        assertEquals(200, list.status(), list.toString());
        assertEquals(2, list.body().size());

        String otherSessionId = null;
        for (JsonNode item : list.body()) {
            if (!item.get("current").booleanValue()) {
                otherSessionId = item.get("id").stringValue();
            }
        }
        assertNotNull(otherSessionId);

        assertEquals(204, call("DELETE", "/auth/sessions/" + otherSessionId, null, s1.access()).status());
        assertEquals(401, call("GET", "/users/me", null, access2).status());
        assertEquals(200, call("GET", "/users/me", null, s1.access()).status());

        assertEquals(204, call("POST", "/auth/logout-all", null, s1.access()).status());
        assertEquals(401, call("GET", "/users/me", null, s1.access()).status());
        assertEquals(401, call("POST", "/auth/refresh", Map.of("refreshToken", s1.refresh()), null).status());
    }

    @Test
    void changePasswordKeepsSessionAndForgotResetRevokesAllSessions() throws Exception {
        var s1 = registerAndLogin("Phone A");
        String newPass1 = "Changed-Pass-123";

        assertEquals(400, call("POST", "/auth/password/change",
                Map.of("currentPassword", "wrong-pass", "newPassword", newPass1), s1.access()).status());
        assertEquals(204, call("POST", "/auth/password/change",
                Map.of("currentPassword", PASSWORD, "newPassword", newPass1), s1.access()).status());
        assertEquals(200, call("GET", "/users/me", null, s1.access()).status());

        assertEquals(202, call("POST", "/auth/password/forgot", Map.of("email", s1.email()), null).status());
        ArgumentCaptor<String> tokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(resetNotifier, atLeastOnce()).sendResetToken(eq(s1.email()), any(), tokenCaptor.capture(), any());
        String rawToken = tokenCaptor.getValue();

        String newPass2 = "Reset-Pass-456";
        assertEquals(204, call("POST", "/auth/password/reset",
                Map.of("token", rawToken, "newPassword", newPass2), null).status());
        assertEquals(400, call("POST", "/auth/password/reset",
                Map.of("token", rawToken, "newPassword", "Another-Pass-789"), null).status());

        assertEquals(401, call("GET", "/users/me", null, s1.access()).status());
        assertEquals(200, call("POST", "/auth/login",
                Map.of("email", s1.email(), "password", newPass2), null).status());
    }

    @Test
    void extendedProfileAndAdminWebClientTypeChecksWork() throws Exception {
        var s1 = registerAndLogin("Phone B");
        Reply before = call("GET", "/users/me", null, s1.access());
        long version = before.body().get("version").longValue();

        Reply updated = call("PATCH", "/users/me", Map.of(
                "version", version,
                "defaultCurrency", "USD",
                "timeZone", "UTC",
                "avatarKey", "avatars/demo.png"
        ), s1.access());
        assertEquals(200, updated.status(), updated.toString());
        assertEquals("USD", updated.body().get("defaultCurrency").stringValue());
        assertEquals("UTC", updated.body().get("timeZone").stringValue());
        assertEquals("avatars/demo.png", updated.body().get("avatarKey").stringValue());

        // Regular USER cannot log in with ADMIN_WEB clientType
        assertEquals(403, call("POST", "/auth/login",
                Map.of("email", s1.email(), "password", PASSWORD, "clientType", "ADMIN_WEB"), null).status());

        jdbc.update("update users set role = 'ADMIN' where id = ?", s1.userId());
        assertEquals(200, call("POST", "/auth/login",
                Map.of("email", s1.email(), "password", PASSWORD, "clientType", "ADMIN_WEB"), null).status());
    }
}
