package com.finsync.service;

import com.finsync.dto.AccountDtos.*;
import com.finsync.security.SessionPrincipal;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.UUID;

public interface AccountService {
    RegisteredUser register(RegisterRequest request);
    TokenPair login(LoginRequest request);
    TokenPair refresh(RefreshRequest request);
    void logout(SessionPrincipal principal);
    void logoutAll(SessionPrincipal principal);
    List<SessionSummary> listSessions(SessionPrincipal principal);
    void revokeSession(SessionPrincipal principal, UUID sessionId);
    void changePassword(SessionPrincipal principal, ChangePasswordRequest request);
    ForgotPasswordResponse requestPasswordReset(ForgotPasswordRequest request);
    void confirmPasswordReset(ResetPasswordRequest request);
    UserProfile profile(SessionPrincipal principal);
    UserProfile updateProfile(SessionPrincipal principal, JsonNode patch);
}
