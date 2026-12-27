package com.finsync.service.impl;

import com.finsync.service.PasswordResetNotifier;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Properties;

@Slf4j
@Component
@ConditionalOnProperty("gmail.refresh.token")
public class GmailPasswordResetNotifier implements PasswordResetNotifier {
    private final RestClient http;
    private final String clientId, clientSecret, refreshToken, sender;

    @Autowired
    public GmailPasswordResetNotifier(@Value("${gmail.client.id}") String clientId,
                                      @Value("${gmail.client.secret}") String clientSecret,
                                      @Value("${gmail.refresh.token}") String refreshToken,
                                      @Value("${gmail.sender}") String sender) {
        this(clientId, clientSecret, refreshToken, sender, buildClient());
    }

    GmailPasswordResetNotifier(String clientId, String clientSecret, String refreshToken,
                               String sender, RestClient http) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.refreshToken = refreshToken;
        this.sender = sender;
        this.http = http;
    }

    private static RestClient buildClient() {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        return RestClient.builder().requestFactory(factory).build();
    }

    private record Token(String access_token) {}

    private String accessToken() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "refresh_token");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("refresh_token", refreshToken);
        var token = http.post().uri("https://oauth2.googleapis.com/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form).retrieve().body(Token.class);
        if (token == null || token.access_token() == null || token.access_token().isBlank()) {
            throw new IllegalStateException("Missing OAuth access token");
        }
        return token.access_token();
    }

    @Override
    public void sendResetToken(String email, String displayName, String rawToken, Instant expiresAt) {
        try {
            var recipient = new InternetAddress(email, true);
            if (recipient.isGroup() || !email.equals(recipient.getAddress())) {
                throw new IllegalArgumentException("Expected a single mailbox");
            }
            var message = new MimeMessage(Session.getInstance(new Properties()));
            message.setFrom(new InternetAddress(sender, "FinSync", "UTF-8"));
            message.setRecipient(MimeMessage.RecipientType.TO, recipient);
            message.setSubject("FinSync - Đặt lại mật khẩu", "UTF-8");
            message.setText("Dán mã sau vào ô Reset token trong FinSync trước " + expiresAt
                    + " (UTC). Mã chỉ dùng được một lần.\n\n" + rawToken
                    + "\n\nKhông chia sẻ mã này. Nếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email này.", "UTF-8");
            var bytes = new ByteArrayOutputStream();
            message.writeTo(bytes);
            String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
            String bearer = accessToken();
            http.post().uri("https://gmail.googleapis.com/gmail/v1/users/me/messages/send")
                    .headers(headers -> headers.setBearerAuth(bearer))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("raw", raw)).retrieve().toBodilessEntity();
        } catch (Exception ex) {
            // Keep the same public response for unknown accounts and delivery failures.
            log.error("Gmail password reset delivery failed ({})", ex.getClass().getSimpleName());
        }
    }
}
