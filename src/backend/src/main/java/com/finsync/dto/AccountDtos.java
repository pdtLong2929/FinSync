package com.finsync.dto;

import com.finsync.entity.AuthSession;
import com.finsync.entity.User;
import com.finsync.entity.enums.ClientType;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.UserRole;

import java.time.Instant;
import java.util.UUID;

public final class AccountDtos {
    private AccountDtos() {}

    public record RegisterRequest(String displayName, String email, String password) {
        @Override public String toString() { return "RegisterRequest[redacted]"; }
    }

    public record LoginRequest(String email, String password, Boolean rememberMe, String deviceLabel, ClientType clientType) {
        public LoginRequest(String email, String password, Boolean rememberMe, String deviceLabel) {
            this(email, password, rememberMe, deviceLabel, null);
        }
        @Override public String toString() { return "LoginRequest[redacted]"; }
    }

    public record RefreshRequest(String refreshToken) {
        @Override public String toString() { return "RefreshRequest[redacted]"; }
    }

    public record ChangePasswordRequest(String currentPassword, String newPassword) {
        @Override public String toString() { return "ChangePasswordRequest[redacted]"; }
    }

    public record ForgotPasswordRequest(String email) {
        @Override public String toString() { return "ForgotPasswordRequest[redacted]"; }
    }

    public record ForgotPasswordResponse(String message) {}

    public record ResetPasswordRequest(String token, String newPassword) {
        @Override public String toString() { return "ResetPasswordRequest[redacted]"; }
    }

    public record RegisteredUser(UUID id, String email, String displayName) {}

    public record TokenPair(String tokenType, String accessToken, long expiresIn,
                            String refreshToken, Instant refreshExpiresAt) {
        @Override public String toString() { return "TokenPair[redacted]"; }
    }

    public record SessionSummary(
            UUID id,
            ClientType clientType,
            String deviceLabel,
            Instant createdAt,
            Instant lastUsedAt,
            Instant expiresAt,
            boolean current
    ) {
        public static SessionSummary from(AuthSession s, UUID currentSessionId) {
            return new SessionSummary(
                    s.getId(),
                    s.getClientType(),
                    s.getDeviceLabel(),
                    s.getCreatedAt(),
                    s.getLastUsedAt(),
                    s.getExpiresAt(),
                    s.getId().equals(currentSessionId)
            );
        }
    }

    public record UserProfile(
            UUID id,
            String email,
            String displayName,
            String phoneNumber,
            Long version,
            CurrencyCode defaultCurrency,
            String timeZone,
            String avatarKey,
            UserRole role
    ) {
        public UserProfile(UUID id, String email, String displayName, String phoneNumber, Long version) {
            this(id, email, displayName, phoneNumber, version,
                    CurrencyCode.VND, "Asia/Ho_Chi_Minh", null, UserRole.USER);
        }

        public static UserProfile from(User user) {
            return new UserProfile(
                    user.getId(),
                    user.getEmail(),
                    user.getDisplayName(),
                    user.getPhoneNumber(),
                    user.getVersion(),
                    user.getDefaultCurrency(),
                    user.getTimeZone(),
                    user.getAvatarKey(),
                    user.getRole()
            );
        }
    }
}
