package com.finsync.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

public final class CurrentUser {
    private CurrentUser() {
    }

    public static Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
            || "anonymousUser".equals(authentication.getPrincipal())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof Jwt jwt) {
            return parseUserId(jwt.getSubject());
        }
        if (principal instanceof Long userId) {
            return userId;
        }
        String value = principal instanceof UserDetails userDetails
            ? userDetails.getUsername()
            : principal instanceof String string ? string : null;
        if (value != null && !value.isBlank()) {
            return parseUserId(value);
        }
        throw new ResponseStatusException(
            HttpStatus.UNAUTHORIZED,
            "Authenticated user principal is not a numeric user ID."
        );
    }

    private static Long parseUserId(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Authenticated user principal is not a numeric user ID.",
                exception
            );
        }
    }
}
