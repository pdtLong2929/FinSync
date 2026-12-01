package com.finsync;

import com.finsync.dto.AccountDtos;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.exception.ApiException;
import com.finsync.service.impl.AccountServiceImpl;
import com.finsync.service.impl.SmtpPasswordResetNotifier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Instant;
import java.util.Iterator;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class AccountValidationTests {

    @Test
    void validatesPasswordsCurrenciesAndIanaTimeZones() {
        assertEquals("Strong-Pass-123", AccountServiceImpl.validatePassword("Strong-Pass-123", "password"));
        assertThrows(ApiException.class, () -> AccountServiceImpl.validatePassword("short", "password"));
        assertThrows(ApiException.class, () -> AccountServiceImpl.validatePassword("\u00e9".repeat(37), "password"));

        assertEquals(CurrencyCode.VND, AccountServiceImpl.parseCurrency("VND"));
        assertEquals(CurrencyCode.USD, AccountServiceImpl.parseCurrency(" USD "));
        assertThrows(ApiException.class, () -> AccountServiceImpl.parseCurrency("EUR"));

        assertEquals("Asia/Ho_Chi_Minh", AccountServiceImpl.normalizeTimeZone(" Asia/Ho_Chi_Minh "));
        assertEquals("UTC", AccountServiceImpl.normalizeTimeZone("UTC"));
        assertThrows(ApiException.class, () -> AccountServiceImpl.normalizeTimeZone("Mars/Olympus"));
    }

    @Test
    void secretDtosRedactSensitiveFieldsAndSmtpNotifierNoOpsSafely() {
        var change = new AccountDtos.ChangePasswordRequest("oldPass123", "newPass123");
        var reset = new AccountDtos.ResetPasswordRequest("raw-token-value", "newPass123");
        var forgot = new AccountDtos.ForgotPasswordRequest("user@example.com");
        assertFalse(change.toString().contains("oldPass123"));
        assertFalse(reset.toString().contains("raw-token-value"));
        assertFalse(forgot.toString().contains("user@example.com"));

        ObjectProvider<JavaMailSender> emptyProvider = new ObjectProvider<>() {
            @Override public JavaMailSender getObject(Object... args) { return null; }
            @Override public JavaMailSender getIfAvailable() { return null; }
            @Override public JavaMailSender getIfUnique() { return null; }
            @Override public JavaMailSender getObject() { return null; }
            @Override public Iterator<JavaMailSender> iterator() { return Stream.<JavaMailSender>empty().iterator(); }
        };
        var notifier = new SmtpPasswordResetNotifier(emptyProvider, "", "no-reply@finsync.local");
        assertDoesNotThrow(() -> notifier.sendResetToken("user@example.com", "Demo", "secret-token", Instant.now()));
    }
}
