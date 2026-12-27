package com.finsync.service.impl;

import com.finsync.service.PasswordResetNotifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** HTTPS transport for hosts that block outbound SMTP. */
@Component
@Primary
@ConditionalOnProperty(name = "brevo.api.key")
public class BrevoPasswordResetNotifier implements PasswordResetNotifier {
    private final RestClient client;
    private final String from;

    public BrevoPasswordResetNotifier(@Value("${brevo.api.key}") String key,
                                      @Value("${finsync.mail.from}") String from) {
        this.from = from;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        client = RestClient.builder().requestFactory(factory).defaultHeader("api-key", key).build();
    }

    @Override
    public void sendResetToken(String email, String displayName, String rawToken, Instant expiresAt) {
        client.post().uri("https://api.brevo.com/v3/smtp/email")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sender", Map.of("email", from),
                        "to", List.of(Map.of("email", email)),
                        "subject", "FinSync Password Reset",
                        "textContent", "Use this one-time token before " + expiresAt + ":\n" + rawToken
                                + "\nIf you did not request this, ignore this email."))
                .retrieve().toBodilessEntity();
    }
}
