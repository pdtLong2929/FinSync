package com.finsync.service;

import java.time.Instant;

/** Delivers single-use password reset tokens without exposing raw secrets in logs. */
public interface PasswordResetNotifier {
    void sendResetToken(String email, String displayName, String rawToken, Instant expiresAt);
}
