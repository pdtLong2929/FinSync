package com.finsync.service.impl;

import com.finsync.service.PasswordResetNotifier;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@ConditionalOnProperty("brevo.api.key")
public class BrevoPasswordResetNotifier implements PasswordResetNotifier {
    private final RestClient client;
    private final String sender;

    @Autowired
    public BrevoPasswordResetNotifier(@Value("${brevo.api.key}") String key,
                                      @Value("${finsync.mail.from}") String sender) {
        this(key, sender, builderWithTimeouts());
    }

    BrevoPasswordResetNotifier(String key, String sender, RestClient.Builder builder) {
        if (key.isBlank() || sender.isBlank()) {
            throw new IllegalArgumentException("Brevo requires an API key and verified sender");
        }
        client = builder.defaultHeader("api-key", key).build();
        this.sender = sender;
    }

    private static RestClient.Builder builderWithTimeouts() {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        return RestClient.builder().requestFactory(factory);
    }

    @Override
    public void sendResetToken(String email, String displayName, String rawToken, Instant expiresAt) {
        try {
            var recipient = new InternetAddress(email, true);
            if (recipient.isGroup() || !email.equals(recipient.getAddress())) return;
            client.post().uri("https://api.brevo.com/v3/smtp/email")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("sender", Map.of("name", "FinSync", "email", sender),
                            "to", List.of(Map.of("email", email)),
                            "subject", "FinSync - Đặt lại mật khẩu",
                            "textContent", "Dán mã sau vào ô Reset token trong FinSync trước " + expiresAt
                                    + " (UTC). Mã chỉ dùng được một lần.\n\n" + rawToken
                                    + "\n\nKhông chia sẻ mã này. Nếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email này."))
                    .retrieve().toBodilessEntity();
        } catch (RestClientResponseException ex) {
            // Preserve the generic public response and keep provider payloads out of logs.
            log.error("Brevo password reset delivery failed (HTTP {})", ex.getStatusCode().value());
        } catch (RestClientException | AddressException ex) {
            log.error("Brevo password reset delivery failed ({})", ex.getClass().getSimpleName());
        }
    }
}
