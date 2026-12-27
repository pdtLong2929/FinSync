package com.finsync.service.impl;

import com.finsync.service.PasswordResetNotifier;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class BrevoPasswordResetNotifierTests {
    @Test
    void renderVariablesSelectExactlyOneTransport() {
        var context = new ApplicationContextRunner().withUserConfiguration(
                BrevoPasswordResetNotifier.class, SmtpPasswordResetNotifier.class);
        context.run(c -> assertInstanceOf(SmtpPasswordResetNotifier.class, c.getBean(PasswordResetNotifier.class)));
        context.withInitializer(c -> c.getEnvironment().getPropertySources().addFirst(
                new SystemEnvironmentPropertySource("render", Map.of(
                        "BREVO_API_KEY", "secret", "FINSYNC_MAIL_FROM", "sender@example.org"))))
                .run(c -> assertInstanceOf(BrevoPasswordResetNotifier.class, c.getBean(PasswordResetNotifier.class)));
    }

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final BrevoPasswordResetNotifier brevo =
            new BrevoPasswordResetNotifier("secret", "sender@example.org", builder);
    private static final String ENDPOINT = "https://api.brevo.com/v3/smtp/email";

    @Test
    void sendsSingleRecipientAndCode() {
        server.expect(requestTo(ENDPOINT))
                .andExpect(header("api-key", "secret"))
                .andExpect(request -> {
                    var bytes = ((MockClientHttpRequest) request).getBodyAsBytes();
                    var json = new ObjectMapper().readTree(bytes);
                    assertEquals("sender@example.org", json.at("/sender/email").asString());
                    assertEquals(1, json.get("to").size());
                    assertEquals("user@example.org", json.at("/to/0/email").asString());
                    assertTrue(json.get("textContent").asString().contains("test-reset-token"));
                }).andRespond(withSuccess());
        brevo.sendResetToken("user@example.org", "Demo", "test-reset-token", Instant.EPOCH);
        server.verify();
    }

    @Test
    void providerFailureDoesNotRevealAccountExistence() {
        server.expect(requestTo(ENDPOINT)).andRespond(withBadRequest());
        assertDoesNotThrow(() -> brevo.sendResetToken("user@example.org", "Demo", "code", Instant.EPOCH));
        server.verify();
    }

    @Test
    void rejectsRecipientListsBeforeCallingBrevo() {
        brevo.sendResetToken("a@example.org,b@example.org", "Demo", "code", Instant.EPOCH);
        server.verify();
    }
}
