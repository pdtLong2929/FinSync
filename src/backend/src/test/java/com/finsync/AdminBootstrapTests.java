package com.finsync;

import com.finsync.config.AdminBootstrapRunner;
import com.finsync.entity.User;
import com.finsync.entity.enums.UserRole;
import com.finsync.entity.enums.UserStatus;
import com.finsync.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AdminBootstrapTests {

    private record Fixture(AdminBootstrapRunner runner, Map<String, User> store, PasswordEncoder encoder) {}

    private static Fixture newFixture() {
        Map<String, User> store = new HashMap<>();
        UserRepository repo = (UserRepository) Proxy.newProxyInstance(
                UserRepository.class.getClassLoader(),
                new Class<?>[]{UserRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findByEmail" -> Optional.ofNullable(store.get((String) args[0]));
                    case "saveAndFlush" -> {
                        User u = (User) args[0];
                        store.put(u.getEmail().trim().toLowerCase(), u);
                        yield u;
                    }
                    default -> throw new UnsupportedOperationException("Unexpected repo call: " + method.getName());
                });

        PlatformTransactionManager txManager = new PlatformTransactionManager() {
            @Override
            public TransactionStatus getTransaction(TransactionDefinition definition) {
                return new SimpleTransactionStatus();
            }
            @Override public void commit(TransactionStatus status) {}
            @Override public void rollback(TransactionStatus status) {}
        };

        PasswordEncoder encoder = new BCryptPasswordEncoder(4);
        AdminBootstrapRunner runner = new AdminBootstrapRunner(
                repo, encoder, txManager, "", "", "FinSync Administrator");
        return new Fixture(runner, store, encoder);
    }

    @Test
    void skipsWhenEmailOrPasswordUnconfigured() {
        Fixture f = newFixture();
        assertFalse(f.runner().bootstrapIfConfigured("", "StrongPass123", "Admin"));
        assertFalse(f.runner().bootstrapIfConfigured("admin@finsync.local", "", "Admin"));
        assertFalse(f.runner().bootstrapIfConfigured(null, null, null));
        assertTrue(f.store().isEmpty());
    }

    @Test
    void rejectsInvalidEmailOrWeakPasswordWithoutCreatingUser() {
        Fixture f = newFixture();
        assertThrows(IllegalStateException.class,
                () -> f.runner().bootstrapIfConfigured("not-an-email", "StrongPass123", "Admin"));
        assertThrows(IllegalStateException.class,
                () -> f.runner().bootstrapIfConfigured("admin@finsync.local", "short", "Admin"));
        assertTrue(f.store().isEmpty());
    }

    @Test
    void createsAdminIdempotentlyWithoutOverwritingExistingAccount() {
        Fixture f = newFixture();

        assertTrue(f.runner().bootstrapIfConfigured(
                "  Admin@FinSync.Local  ", "Bootstrap-Pass-123", "  Primary Admin  "));
        assertEquals(1, f.store().size());

        User saved = f.store().get("admin@finsync.local");
        assertNotNull(saved);
        assertEquals("Primary Admin", saved.getDisplayName());
        assertEquals(UserRole.ADMIN, saved.getRole());
        assertEquals(UserStatus.ACTIVE, saved.getStatus());
        assertTrue(f.encoder().matches("Bootstrap-Pass-123", saved.getPasswordHash()));
        String originalHash = saved.getPasswordHash();

        // Second invocation with different password must skip without overwriting existing account
        assertFalse(f.runner().bootstrapIfConfigured(
                "admin@finsync.local", "Different-Pass-999", "Changed Name"));
        assertEquals(originalHash, f.store().get("admin@finsync.local").getPasswordHash());
    }
}
