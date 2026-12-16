package com.finsync.admin.service;

import com.finsync.admin.dto.AdminDtos.AdminLoginResponse;
import com.finsync.admin.entity.AdminAuditLogEntity;
import com.finsync.admin.repository.AdminAuditLogRepository;
import com.finsync.auth.dto.AuthResponse;
import com.finsync.auth.dto.LoginRequest;
import com.finsync.auth.entity.UserEntity;
import com.finsync.auth.repository.UserRepository;
import com.finsync.auth.service.AuthService;
import com.finsync.finance.dto.ApiDomainException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAuthService {

    private static final long ADMIN_SESSION_TTL_MS = Duration.ofHours(1).toMillis();
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration ATTEMPT_WINDOW = Duration.ofMinutes(5);
    private static final Duration LOCKOUT_DURATION = Duration.ofMinutes(15);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final AdminAuditLogRepository auditLogRepository;
    private final ConcurrentHashMap<String, Deque<Instant>> failuresByIp = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> lockedUntilByIp = new ConcurrentHashMap<>();

    public AdminAuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AuthService authService,
        AdminAuditLogRepository auditLogRepository
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authService = authService;
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(noRollbackFor = ApiDomainException.class)
    public AdminLoginResponse login(LoginRequest request, String remoteIp, String userAgent) {
        Instant now = Instant.now();
        String clientIp = (remoteIp == null || remoteIp.isBlank()) ? "unknown" : remoteIp.trim();
        checkRateLimit(clientIp, now);

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            recordFailure(clientIp, email, null, "ADMIN_LOGIN_FAILED", "Password length exceeded", remoteIp, userAgent, now);
            throw new ApiDomainException(
                HttpStatus.UNAUTHORIZED,
                "INVALID_CREDENTIALS",
                "Invalid administrator email or password."
            );
        }

        UserEntity user = userRepository.findByEmail(email).orElse(null);
        if (user == null
            || user.getPasswordHash() == null
            || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            recordFailure(
                clientIp,
                email,
                user == null ? null : user.getId(),
                "ADMIN_LOGIN_FAILED",
                "Invalid administrator credentials",
                remoteIp,
                userAgent,
                now
            );
            throw new ApiDomainException(
                HttpStatus.UNAUTHORIZED,
                "INVALID_CREDENTIALS",
                "Invalid administrator email or password."
            );
        }

        if (!"ADMIN".equals(user.getRole())) {
            recordFailure(
                clientIp,
                email,
                user.getId(),
                "ADMIN_LOGIN_DENIED",
                "Regular user attempted Admin Console login",
                remoteIp,
                userAgent,
                now
            );
            throw new ApiDomainException(
                HttpStatus.FORBIDDEN,
                "INSUFFICIENT_PRIVILEGES",
                "Access Denied: Your account does not possess administrative privileges."
            );
        }

        if (!"ACTIVE".equals(user.getStatus())) {
            recordFailure(
                clientIp,
                email,
                user.getId(),
                "ADMIN_LOGIN_LOCKED",
                "Locked admin account login attempt",
                remoteIp,
                userAgent,
                now
            );
            throw new ApiDomainException(
                HttpStatus.FORBIDDEN,
                "ACCOUNT_LOCKED",
                "Your account has been locked. Please contact support@finsync.app."
            );
        }

        failuresByIp.remove(clientIp);
        lockedUntilByIp.remove(clientIp);
        user.recordLogin(now);
        userRepository.save(user);
        auditLogRepository.save(new AdminAuditLogEntity(
            user.getId(),
            email,
            "ADMIN_LOGIN_SUCCESS",
            user.getId(),
            null,
            "Admin Portal login succeeded",
            null,
            truncate(remoteIp, 64),
            truncate(userAgent, 255),
            now
        ));

        AuthResponse token = authService.createToken(user, ADMIN_SESSION_TTL_MS);
        return new AdminLoginResponse(
            token.accessToken(),
            token.tokenType(),
            token.expiresAt(),
            user.getId().toString(),
            user.getEmail(),
            user.getDisplayName(),
            user.getRole()
        );
    }

    private void checkRateLimit(String clientIp, Instant now) {
        Instant lockedUntil = lockedUntilByIp.get(clientIp);
        if (lockedUntil != null) {
            if (now.isBefore(lockedUntil)) {
                long remaining = Math.max(1L, Duration.between(now, lockedUntil).getSeconds());
                throw new ApiDomainException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMIT_LOCKED",
                    "Too many failed login attempts. Console access locked.",
                    Map.of("retryAfterSeconds", remaining)
                );
            }
            lockedUntilByIp.remove(clientIp, lockedUntil);
            failuresByIp.remove(clientIp);
        }
    }

    private void recordFailure(
        String clientIp,
        String email,
        Long userId,
        String action,
        String reason,
        String remoteIp,
        String userAgent,
        Instant now
    ) {
        auditLogRepository.save(new AdminAuditLogEntity(
            userId,
            email,
            action,
            userId,
            null,
            reason,
            null,
            truncate(remoteIp, 64),
            truncate(userAgent, 255),
            now
        ));

        Deque<Instant> attempts = failuresByIp.computeIfAbsent(clientIp, ignored -> new ConcurrentLinkedDeque<>());
        Instant cutoff = now.minus(ATTEMPT_WINDOW);
        while (attempts.peekFirst() != null && attempts.peekFirst().isBefore(cutoff)) {
            attempts.pollFirst();
        }
        attempts.addLast(now);
        if (attempts.size() >= MAX_ATTEMPTS) {
            lockedUntilByIp.put(clientIp, now.plus(LOCKOUT_DURATION));
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
