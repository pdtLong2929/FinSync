package com.finsync.config;

import com.finsync.entity.User;
import com.finsync.entity.enums.UserRole;
import com.finsync.entity.enums.UserStatus;
import com.finsync.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Locale;
import java.util.Optional;

/**
 * Opt-in, idempotent bootstrapper for creating an initial ADMIN account via environment
 * variables without hardcoding credentials in source code or Flyway migrations.
 */
@Slf4j
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final TransactionTemplate tx;
    private final String bootstrapEmail;
    private final String bootstrapPassword;
    private final String bootstrapDisplayName;

    public AdminBootstrapRunner(
            UserRepository users,
            PasswordEncoder passwords,
            PlatformTransactionManager txManager,
            @Value("${finsync.bootstrap.admin.email:}") String bootstrapEmail,
            @Value("${finsync.bootstrap.admin.password:}") String bootstrapPassword,
            @Value("${finsync.bootstrap.admin.display-name:FinSync Administrator}") String bootstrapDisplayName
    ) {
        this.users = users;
        this.passwords = passwords;
        this.tx = new TransactionTemplate(txManager);
        this.bootstrapEmail = bootstrapEmail;
        this.bootstrapPassword = bootstrapPassword;
        this.bootstrapDisplayName = bootstrapDisplayName;
    }

    @Override
    public void run(ApplicationArguments args) {
        bootstrapIfConfigured(bootstrapEmail, bootstrapPassword, bootstrapDisplayName);
    }

    /**
     * Creates the configured ADMIN account when absent. Returns {@code true} if a new account
     * was created, {@code false} if bootstrap is disabled or the email already exists.
     */
    public boolean bootstrapIfConfigured(String email, String password, String displayName) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return false;
        }
        String normalizedEmail = normalizeAndValidateEmail(email);
        validatePassword(password);
        String normalizedName = normalizeDisplayName(displayName);
        String encodedHash = passwords.encode(password);

        Boolean created = tx.execute(status -> {
            Optional<User> existing = users.findByEmail(normalizedEmail);
            if (existing.isPresent()) {
                log.info("Admin bootstrap skipped for {}: account already exists (role={})",
                        normalizedEmail, existing.get().getRole());
                return Boolean.FALSE;
            }
            User admin = new User();
            admin.setEmail(normalizedEmail);
            admin.setDisplayName(normalizedName);
            admin.setPasswordHash(encodedHash);
            admin.setRole(UserRole.ADMIN);
            admin.setStatus(UserStatus.ACTIVE);
            users.saveAndFlush(admin);
            log.info("Bootstrapped initial ADMIN account: {}", normalizedEmail);
            return Boolean.TRUE;
        });
        return Boolean.TRUE.equals(created);
    }

    private static String normalizeAndValidateEmail(String rawEmail) {
        String normalized = rawEmail.trim().toLowerCase(Locale.ROOT);
        int at = normalized.indexOf('@');
        if (normalized.length() > 254 || at <= 0 || at >= normalized.length() - 1 || normalized.contains(" ")) {
            throw new IllegalStateException("FINSYNC_BOOTSTRAP_ADMIN_EMAIL must be a valid email address");
        }
        return normalized;
    }

    private static void validatePassword(String password) {
        if (password.length() < 8 || password.length() > 128) {
            throw new IllegalStateException("FINSYNC_BOOTSTRAP_ADMIN_PASSWORD must be 8-128 characters");
        }
    }

    private static String normalizeDisplayName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "FinSync Administrator";
        }
        String trimmed = rawName.trim();
        return trimmed.length() <= 100 ? trimmed : trimmed.substring(0, 100);
    }
}
