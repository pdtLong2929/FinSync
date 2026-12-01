package com.finsync.service.impl;

import com.finsync.dto.AccountDtos.*;
import com.finsync.entity.AuthSession;
import com.finsync.entity.PasswordResetToken;
import com.finsync.entity.User;
import com.finsync.entity.enums.ClientType;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.UserRole;
import com.finsync.entity.enums.UserStatus;
import com.finsync.exception.ApiException;
import com.finsync.repository.AuthSessionRepository;
import com.finsync.repository.PasswordResetTokenRepository;
import com.finsync.repository.UserRepository;
import com.finsync.security.JwtTokens;
import com.finsync.security.SessionPrincipal;
import com.finsync.security.TokenBlacklist;
import com.finsync.service.AccountService;
import com.finsync.service.PasswordResetNotifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class AccountServiceImpl implements AccountService {
    private static final long RESET_TOKEN_TTL_MINUTES = 30L;

    private final UserRepository users;
    private final AuthSessionRepository sessions;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordResetNotifier resetNotifier;
    private final PasswordEncoder passwords;
    private final JwtTokens tokens;
    private final TokenBlacklist blacklist;
    private final TransactionTemplate tx;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    public AccountServiceImpl(
            UserRepository users,
            AuthSessionRepository sessions,
            PasswordResetTokenRepository resetTokens,
            PasswordResetNotifier resetNotifier,
            PasswordEncoder passwords,
            JwtTokens tokens,
            TokenBlacklist blacklist,
            PlatformTransactionManager manager
    ) {
        this.users = users;
        this.sessions = sessions;
        this.resetTokens = resetTokens;
        this.resetNotifier = resetNotifier;
        this.passwords = passwords;
        this.tokens = tokens;
        this.blacklist = blacklist;
        this.tx = new TransactionTemplate(manager);
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Override
    public RegisteredUser register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        String name = normalizeDisplayName(request.displayName());
        String password = validatePassword(request.password(), "password");
        String encoded = passwords.encode(password);
        return tx.execute(status -> {
            if (users.existsByEmail(email)) {
                throw new ApiException(409, "EMAIL_ALREADY_EXISTS", "Email is already registered");
            }
            User user = new User();
            user.setEmail(email);
            user.setDisplayName(name);
            user.setPasswordHash(encoded);
            users.saveAndFlush(user);
            return new RegisteredUser(user.getId(), user.getEmail(), user.getDisplayName());
        });
    }

    @Override
    public TokenPair login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        String password = request.password();
        if (password == null || password.isEmpty() || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw invalidCredentials();
        }
        if (request.deviceLabel() != null && request.deviceLabel().length() > 200) {
            throw ApiException.invalid("deviceLabel", "Maximum length is 200");
        }
        ClientType clientType = request.clientType() == null ? ClientType.MOBILE : request.clientType();
        return tx.execute(status -> {
            // Project only the ID before locking to avoid stale managed account state.
            var id = users.findIdByEmail(email);
            if (id.isEmpty()) {
                passwords.matches(password, dummyHash);
                throw invalidCredentials();
            }
            User user = users.findByIdForUpdate(id.get()).orElseThrow(this::invalidCredentials);
            if (!passwords.matches(password, user.getPasswordHash())) {
                throw invalidCredentials();
            }
            requireActive(user);
            if (clientType == ClientType.ADMIN_WEB && user.getRole() != UserRole.ADMIN) {
                throw new ApiException(403, "ADMIN_REQUIRED", "Administrator role is required");
            }
            AuthSession session = new AuthSession();
            String refresh = newOpaqueToken();
            session.setUser(user);
            session.setRefreshTokenHash(hash(refresh));
            session.setClientType(clientType);
            session.setDeviceLabel(request.deviceLabel());
            session.setExpiresAt(Instant.now().plus(Boolean.TRUE.equals(request.rememberMe()) ? 30 : 7, ChronoUnit.DAYS));
            sessions.saveAndFlush(session);
            return pair(session, refresh);
        });
    }

    @Override
    public TokenPair refresh(RefreshRequest request) {
        if (request.refreshToken() == null || !request.refreshToken().matches("[A-Za-z0-9_-]{43}")) {
            throw invalidRefresh();
        }
        String oldHash = hash(request.refreshToken());
        return tx.execute(status -> {
            var identity = sessions.findIdentityByHash(oldHash).orElseThrow(this::invalidRefresh);
            User user = users.findByIdForUpdate(identity.getUserId()).orElseThrow(this::invalidRefresh);
            AuthSession session = sessions.findByIdForUpdate(identity.getId()).orElseThrow(this::invalidRefresh);
            if (!oldHash.equals(session.getRefreshTokenHash()) || session.getRevokedAt() != null
                    || !session.getExpiresAt().isAfter(Instant.now().plusSeconds(1))) {
                throw invalidRefresh();
            }
            requireActive(user);
            String refresh = newOpaqueToken();
            session.setRefreshTokenHash(hash(refresh));
            session.setLastUsedAt(Instant.now());
            sessions.flush();
            return pair(session, refresh);
        });
    }

    @Override
    public void logout(SessionPrincipal principal) {
        tx.executeWithoutResult(status -> {
            lockedUser(principal);
            AuthSession session = sessions.findByIdForUpdate(principal.sessionId()).orElseThrow(ApiException::unauthorized);
            session.setRevokedAt(Instant.now());
            sessions.flush();
        });
        // Commit PostgreSQL revocation first. Redis failure must never resurrect the session.
        blacklist.revoke(principal);
    }

    @Override
    public void logoutAll(SessionPrincipal principal) {
        tx.executeWithoutResult(status -> {
            User user = lockedUser(principal);
            Instant now = Instant.now();
            revokeAllActiveSessions(user.getId(), now);
        });
        blacklist.revoke(principal);
    }

    @Override
    public List<SessionSummary> listSessions(SessionPrincipal principal) {
        return tx.execute(status -> {
            User user = lockedUser(principal);
            return sessions.findAllByUser_IdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(
                            user.getId(), Instant.now())
                    .stream()
                    .map(s -> SessionSummary.from(s, principal.sessionId()))
                    .toList();
        });
    }

    @Override
    public void revokeSession(SessionPrincipal principal, UUID sessionId) {
        if (sessionId == null) {
            throw ApiException.invalid("sessionId", "Session ID is required");
        }
        tx.executeWithoutResult(status -> {
            User user = lockedUser(principal);
            AuthSession target = sessions.findByIdForUpdate(sessionId)
                    .orElseThrow(() -> new ApiException(404, "SESSION_NOT_FOUND", "Session not found"));
            if (!target.getUser().getId().equals(user.getId())) {
                throw new ApiException(404, "SESSION_NOT_FOUND", "Session not found");
            }
            if (target.getRevokedAt() == null) {
                target.setRevokedAt(Instant.now());
                sessions.flush();
            }
        });
        if (sessionId.equals(principal.sessionId())) {
            blacklist.revoke(principal);
        }
    }

    @Override
    public void changePassword(SessionPrincipal principal, ChangePasswordRequest request) {
        if (request == null) {
            throw ApiException.invalid("body", "Request body is required");
        }
        String current = request.currentPassword();
        if (current == null || current.isEmpty() || current.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.invalid("currentPassword", "Current password is required");
        }
        String next = validatePassword(request.newPassword(), "newPassword");
        if (next.equals(current)) {
            throw ApiException.invalid("newPassword", "New password must differ from current password");
        }
        String encoded = passwords.encode(next);
        tx.executeWithoutResult(status -> {
            User user = lockedUser(principal);
            if (!passwords.matches(current, user.getPasswordHash())) {
                throw new ApiException(400, "INVALID_CURRENT_PASSWORD", "Current password is incorrect");
            }
            user.setPasswordHash(encoded);
            users.flush();
        });
    }

    @Override
    public ForgotPasswordResponse requestPasswordReset(ForgotPasswordRequest request) {
        if (request == null) {
            throw ApiException.invalid("body", "Request body is required");
        }
        String email = normalizeEmail(request.email());
        String rawToken = newOpaqueToken();
        String tokenHash = hash(rawToken);
        Instant expiresAt = Instant.now().plus(RESET_TOKEN_TTL_MINUTES, ChronoUnit.MINUTES);

        String recipientName = tx.execute(status -> {
            var userId = users.findIdByEmail(email);
            if (userId.isEmpty()) {
                return null;
            }
            User user = users.findByIdForUpdate(userId.get()).orElse(null);
            if (user == null || user.getStatus() != UserStatus.ACTIVE) {
                return null;
            }
            Instant now = Instant.now();
            for (PasswordResetToken open : resetTokens.findAllByUser_IdAndConsumedAtIsNullAndRevokedAtIsNull(user.getId())) {
                open.setRevokedAt(now);
            }
            PasswordResetToken token = new PasswordResetToken();
            token.setUser(user);
            token.setTokenHash(tokenHash);
            token.setExpiresAt(expiresAt);
            resetTokens.saveAndFlush(token);
            return user.getDisplayName();
        });

        if (recipientName != null) {
            resetNotifier.sendResetToken(email, recipientName, rawToken, expiresAt);
        }
        return new ForgotPasswordResponse("If the account is eligible, password reset instructions have been sent.");
    }

    @Override
    public void confirmPasswordReset(ResetPasswordRequest request) {
        if (request == null) {
            throw ApiException.invalid("body", "Request body is required");
        }
        if (request.token() == null || !request.token().matches("[A-Za-z0-9_-]{43}")) {
            throw invalidResetToken();
        }
        String newPassword = validatePassword(request.newPassword(), "newPassword");
        String encoded = passwords.encode(newPassword);
        String tokenHash = hash(request.token());

        tx.executeWithoutResult(status -> {
            var identity = resetTokens.findIdentityByTokenHash(tokenHash).orElseThrow(this::invalidResetToken);
            User user = users.findByIdForUpdate(identity.getUserId()).orElseThrow(this::invalidResetToken);
            PasswordResetToken token = resetTokens.findByIdForUpdate(identity.getId())
                    .orElseThrow(this::invalidResetToken);
            Instant now = Instant.now();
            if (!tokenHash.equals(token.getTokenHash()) || !token.isUsableAt(now)) {
                throw invalidResetToken();
            }
            requireActive(user);
            user.setPasswordHash(encoded);
            token.setConsumedAt(now);
            for (PasswordResetToken open : resetTokens.findAllByUser_IdAndConsumedAtIsNullAndRevokedAtIsNull(user.getId())) {
                if (!open.getId().equals(token.getId())) {
                    open.setRevokedAt(now);
                }
            }
            revokeAllActiveSessions(user.getId(), now);
            users.flush();
            resetTokens.flush();
        });
    }

    @Override
    public UserProfile profile(SessionPrincipal principal) {
        return tx.execute(status -> UserProfile.from(lockedUser(principal)));
    }

    @Override
    public UserProfile updateProfile(SessionPrincipal principal, JsonNode patch) {
        if (!patch.isObject()) {
            throw ApiException.invalid("body", "Expected a JSON object");
        }
        for (String field : patch.propertyNames()) {
            if (!Set.of("version", "displayName", "phoneNumber", "defaultCurrency", "timeZone", "avatarKey").contains(field)) {
                throw ApiException.invalid(field, "Field is not allowed");
            }
        }
        JsonNode version = patch.get("version");
        if (version == null || !version.isIntegralNumber() || !version.canConvertToLong() || version.longValue() < 0) {
            throw ApiException.invalid("version", "A non-negative integer is required");
        }
        boolean hasName = patch.has("displayName");
        boolean hasPhone = patch.has("phoneNumber");
        boolean hasCurrency = patch.has("defaultCurrency");
        boolean hasTimeZone = patch.has("timeZone");
        boolean hasAvatar = patch.has("avatarKey");
        if (!hasName && !hasPhone && !hasCurrency && !hasTimeZone && !hasAvatar) {
            throw ApiException.invalid("body", "Provide a profile field to update");
        }
        String displayName = hasName ? normalizeDisplayName(text(patch.get("displayName"), "displayName", false)) : null;
        String phone = hasPhone ? normalizePhone(text(patch.get("phoneNumber"), "phoneNumber", true)) : null;
        CurrencyCode defaultCurrency = hasCurrency
                ? parseCurrency(text(patch.get("defaultCurrency"), "defaultCurrency", false))
                : null;
        String timeZone = hasTimeZone ? normalizeTimeZone(text(patch.get("timeZone"), "timeZone", false)) : null;
        String avatarKey = hasAvatar ? normalizeAvatarKey(text(patch.get("avatarKey"), "avatarKey", true)) : null;

        return tx.execute(status -> {
            User user = lockedUser(principal);
            if (user.getVersion() != version.longValue()) {
                throw new ApiException(409, "PROFILE_VERSION_CONFLICT", "Profile changed; reload before saving");
            }
            if (hasName) user.setDisplayName(displayName);
            if (hasPhone) user.setPhoneNumber(phone);
            if (hasCurrency) user.setDefaultCurrency(defaultCurrency);
            if (hasTimeZone) user.setTimeZone(timeZone);
            if (hasAvatar) user.setAvatarKey(avatarKey);
            users.flush();
            return UserProfile.from(user);
        });
    }

    private void revokeAllActiveSessions(UUID userId, Instant now) {
        for (AuthSession session : sessions.findAllByUser_IdAndRevokedAtIsNullOrderById(userId)) {
            session.setRevokedAt(now);
        }
        sessions.flush();
    }

    private User lockedUser(SessionPrincipal principal) {
        User user = users.findByIdForUpdate(principal.userId()).orElseThrow(ApiException::unauthorized);
        AuthSession session = sessions.findByIdForUpdate(principal.sessionId()).orElseThrow(ApiException::unauthorized);
        if (!session.getUser().getId().equals(user.getId()) || session.getRevokedAt() != null
                || !session.getExpiresAt().isAfter(Instant.now())) {
            throw ApiException.unauthorized();
        }
        requireActive(user);
        return user;
    }

    private TokenPair pair(AuthSession session, String refresh) {
        String access = tokens.issue(session.getUser().getId(), session.getId(), session.getExpiresAt());
        long seconds = Math.min(tokens.ttlSeconds(), Math.max(0, ChronoUnit.SECONDS.between(Instant.now(), session.getExpiresAt())));
        return new TokenPair("Bearer", access, seconds, refresh, session.getExpiresAt());
    }

    private void requireActive(User user) {
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ApiException(403, "ACCOUNT_LOCKED", "Account is locked");
        }
    }

    private ApiException invalidCredentials() {
        return new ApiException(401, "INVALID_CREDENTIALS", "Invalid email or password");
    }

    private ApiException invalidRefresh() {
        return new ApiException(401, "INVALID_REFRESH_TOKEN", "Refresh token is invalid or expired");
    }

    private ApiException invalidResetToken() {
        return new ApiException(400, "INVALID_RESET_TOKEN", "Password reset token is invalid or expired");
    }

    public static String normalizeEmail(String value) {
        if (value == null) {
            throw ApiException.invalid("email", "Email is required");
        }
        String email = value.trim().toLowerCase(Locale.ROOT);
        if (email.length() > 254 || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw ApiException.invalid("email", "Enter a valid email address");
        }
        return email;
    }

    public static String normalizeDisplayName(String value) {
        if (value == null || value.trim().isEmpty() || value.trim().length() > 100) {
            throw ApiException.invalid("displayName", "Use 1 to 100 characters");
        }
        return value.trim();
    }

    public static String validatePassword(String password, String field) {
        if (password == null || password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.invalid(field, "Use at least 8 characters and at most 72 UTF-8 bytes");
        }
        return password;
    }

    public static CurrencyCode parseCurrency(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw ApiException.invalid("defaultCurrency", "Supported currencies are VND and USD");
        }
        try {
            return CurrencyCode.valueOf(value.trim());
        } catch (IllegalArgumentException ex) {
            throw ApiException.invalid("defaultCurrency", "Supported currencies are VND and USD");
        }
    }

    public static String normalizeTimeZone(String value) {
        if (value == null || value.trim().isEmpty() || value.trim().length() > 64) {
            throw ApiException.invalid("timeZone", "Enter a valid IANA time zone");
        }
        String tz = value.trim();
        try {
            ZoneId.of(tz);
        } catch (DateTimeException ex) {
            throw ApiException.invalid("timeZone", "Enter a valid IANA time zone");
        }
        return tz;
    }

    private static String normalizeAvatarKey(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String key = value.trim();
        if (key.length() > 512) {
            throw ApiException.invalid("avatarKey", "Maximum length is 512");
        }
        return key;
    }

    private String text(JsonNode node, String field, boolean nullable) {
        if (nullable && node.isNull()) {
            return null;
        }
        if (!node.isTextual()) {
            throw ApiException.invalid(field, "Expected a string");
        }
        return node.stringValue();
    }

    private String normalizePhone(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String phone = value.trim();
        if (phone.length() > 30 || !phone.matches("[0-9+() -]+") || !phone.matches(".*[0-9].*")) {
            throw ApiException.invalid("phoneNumber", "Enter a phone number of at most 30 characters");
        }
        return phone;
    }

    private String newOpaqueToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
