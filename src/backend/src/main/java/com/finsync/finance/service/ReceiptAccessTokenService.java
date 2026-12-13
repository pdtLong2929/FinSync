package com.finsync.finance.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReceiptAccessTokenService {

    private static final long TOKEN_LIFETIME_SECONDS = 300;
    private final SecretKey signingKey;

    public ReceiptAccessTokenService(SecretKey jwtSecretKey) {
        this.signingKey = jwtSecretKey;
    }

    public IssuedToken issue(Long userId, Long transactionId, Long attachmentId) {
        Instant expiresAt = Instant.now().plusSeconds(TOKEN_LIFETIME_SECONDS);
        String payload = userId + ":" + transactionId + ":" + attachmentId + ":" + expiresAt.getEpochSecond();
        String encodedPayload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return new IssuedToken(encodedPayload + "." + signature(encodedPayload), expiresAt);
    }

    public void verify(String token, Long userId, Long transactionId, Long attachmentId) {
        if (token == null || token.isBlank()) {
            throw forbidden();
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 2 || !MessageDigest.isEqual(
                signature(parts[0]).getBytes(StandardCharsets.US_ASCII),
                parts[1].getBytes(StandardCharsets.US_ASCII))) {
            throw forbidden();
        }

        try {
            String payload = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
            String[] fields = payload.split(":", -1);
            if (fields.length != 4
                || !userId.equals(Long.parseLong(fields[0]))
                || !transactionId.equals(Long.parseLong(fields[1]))
                || !attachmentId.equals(Long.parseLong(fields[2]))
                || Instant.now().getEpochSecond() >= Long.parseLong(fields[3])) {
                throw forbidden();
            }
        } catch (IllegalArgumentException exception) {
            throw forbidden();
        }
    }

    private String signature(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(signingKey);
            return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.US_ASCII)));
        } catch (java.security.GeneralSecurityException exception) {
            throw new IllegalStateException("Receipt access token signing failed.", exception);
        }
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Receipt access token is invalid or expired.");
    }

    public record IssuedToken(String value, Instant expiresAt) {
    }
}
