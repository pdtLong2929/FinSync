package com.finsync.service.impl;

import com.finsync.service.PasswordResetNotifier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Sends password recovery instructions over SMTP when {@code spring.mail.host} is configured;
 * otherwise performs a safe redacted no-op for local development and automated test suites.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "gmail.refresh.token", havingValue = "false", matchIfMissing = true)
public class SmtpPasswordResetNotifier implements PasswordResetNotifier {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String mailHost;
    private final String fromAddress;

    public SmtpPasswordResetNotifier(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${finsync.mail.from:no-reply@finsync.local}") String fromAddress
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailHost = mailHost;
        this.fromAddress = fromAddress;
    }

    @Override
    public void sendResetToken(String email, String displayName, String rawToken, Instant expiresAt) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null || mailHost == null || mailHost.isBlank()) {
            log.info("SMTP not configured; password reset token issued (email={}, expiresAt={})",
                    redactEmail(email), expiresAt);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(email);
        message.setSubject("FinSync Password Reset Request");
        message.setText("Hello " + displayName + ",\n\n"
                + "Use the one-time reset token below before " + expiresAt + ":\n"
                + rawToken + "\n\n"
                + "If you did not request a password reset, you can safely ignore this message.\n");
        sender.send(message);
    }

    private static String redactEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
