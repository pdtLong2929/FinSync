package com.finsync.admin.service;

import com.finsync.auth.entity.UserEntity;
import com.finsync.auth.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String bootstrapEmail;
    private final String bootstrapPassword;
    private final String bootstrapName;

    public AdminBootstrapRunner(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        @Value("${app.admin.bootstrap-email:}") String bootstrapEmail,
        @Value("${app.admin.bootstrap-password:}") String bootstrapPassword,
        @Value("${app.admin.bootstrap-name:FinSync Administrator}") String bootstrapName
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.bootstrapEmail = bootstrapEmail == null ? "" : bootstrapEmail.trim();
        this.bootstrapPassword = bootstrapPassword == null ? "" : bootstrapPassword;
        this.bootstrapName = bootstrapName == null || bootstrapName.isBlank()
            ? "FinSync Administrator"
            : bootstrapName.trim();
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (bootstrapEmail.isEmpty() || bootstrapPassword.isEmpty()) {
            return;
        }
        if (bootstrapPassword.length() < 12
            || bootstrapPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            log.warn("Skipping admin bootstrap: FINSYNC_BOOTSTRAP_ADMIN_PASSWORD must be 12..72 bytes.");
            return;
        }
        String normalizedEmail = bootstrapEmail.toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            return;
        }
        UserEntity admin = new UserEntity(
            normalizedEmail,
            passwordEncoder.encode(bootstrapPassword),
            "VND",
            "UTC",
            "ACTIVE"
        );
        admin.promoteToAdmin(bootstrapName, Instant.now());
        userRepository.save(admin);
        log.info("Bootstrapped administrator account for {}", normalizedEmail);
    }
}
