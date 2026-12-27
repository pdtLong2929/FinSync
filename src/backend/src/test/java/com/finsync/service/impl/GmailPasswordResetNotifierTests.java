package com.finsync.service.impl;

import com.finsync.service.PasswordResetNotifier;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import java.util.Map;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.Base64;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GmailPasswordResetNotifierTests {
    @Test
    void renderVariablesSelectExactlyOneTransport() {
        var context = new ApplicationContextRunner().withUserConfiguration(
                GmailPasswordResetNotifier.class, SmtpPasswordResetNotifier.class);
        context.run(c -> assertInstanceOf(SmtpPasswordResetNotifier.class, c.getBean(PasswordResetNotifier.class)));
        context.withInitializer(c -> c.getEnvironment().getPropertySources().addFirst(
                new SystemEnvironmentPropertySource("render", Map.of(
                        "GMAIL_CLIENT_ID", "client", "GMAIL_CLIENT_SECRET", "secret",
                        "GMAIL_REFRESH_TOKEN", "refresh", "GMAIL_SENDER", "sender@example.org"))))
                .run(c -> assertInstanceOf(GmailPasswordResetNotifier.class, c.getBean(PasswordResetNotifier.class)));
    }

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GmailPasswordResetNotifier gmail = new GmailPasswordResetNotifier(
            "client", "secret", "refresh", "sender@example.org", builder.build());

    @Test
    void exchangesRefreshTokenAndSendsSingleRecipientMime() {
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(content().string("grant_type=refresh_token&client_id=client&client_secret=secret&refresh_token=refresh"))
                .andRespond(withSuccess("{\"access_token\":\"access\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://gmail.googleapis.com/gmail/v1/users/me/messages/send"))
                .andExpect(header("Authorization", "Bearer access"))
                .andExpect(request -> {
                    try {
                        var body = ((MockClientHttpRequest) request).getBodyAsBytes();
                        String raw = new ObjectMapper().readTree(body).get("raw").asString();
                        var message = new MimeMessage(Session.getInstance(new Properties()),
                                new ByteArrayInputStream(Base64.getUrlDecoder().decode(raw)));
                        assertEquals(1, message.getAllRecipients().length);
                        assertEquals("user@example.org", message.getAllRecipients()[0].toString());
                        assertEquals("FinSync - Đặt lại mật khẩu", message.getSubject());
                        assertTrue(message.getContent().toString().contains("test-reset-token"));
                    } catch (Exception ex) {
                        throw new AssertionError(ex);
                    }
                }).andRespond(withSuccess());
        gmail.sendResetToken("user@example.org", "Demo", "test-reset-token", Instant.EPOCH);
        server.verify();
    }

    @Test
    void failedAuthorizationDoesNotSendOrExposeError() {
        server.expect(requestTo("https://oauth2.googleapis.com/token")).andRespond(withBadRequest());
        assertDoesNotThrow(() -> gmail.sendResetToken("user@example.org", "Demo", "code", Instant.EPOCH));
        server.verify();
    }

    @Test
    void rejectsRecipientListsBeforeCallingGoogle() {
        gmail.sendResetToken("a@example.org,b@example.org", "Demo", "code", Instant.EPOCH);
        server.verify();
    }
}
