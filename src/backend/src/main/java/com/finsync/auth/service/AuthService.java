package com.finsync.auth.service;

import com.finsync.auth.dto.AuthResponse;
import com.finsync.auth.dto.LoginRequest;
import com.finsync.auth.dto.RegisterRequest;
import com.finsync.auth.entity.UserEntity;
import com.finsync.auth.repository.UserRepository;
import com.finsync.finance.dto.ApiDomainException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final long expirationMs;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtEncoder jwtEncoder,
        @Value("${app.security.jwt.expiration-ms}") long expirationMs
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.expirationMs = expirationMs;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is too long.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }

        UserEntity user = new UserEntity(
            email,
            passwordEncoder.encode(request.password()),
            "VND",
            "UTC",
            "ACTIVE"
        );
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "An account with this email already exists.",
                exception
            );
        }
        return createToken(user, expirationMs);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
        String email = normalizeEmail(request.email());
        UserEntity user = userRepository.findByEmail(email)
            .filter(candidate -> candidate.getPasswordHash() != null)
            .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password."
            ));
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new ApiDomainException(
                HttpStatus.FORBIDDEN,
                "ACCOUNT_LOCKED",
                "Your account has been locked due to a policy violation. Please contact support@finsync.app."
            );
        }
        user.recordLogin(Instant.now());
        userRepository.save(user);
        return createToken(user, expirationMs);
    }

    public AuthResponse createToken(UserEntity user, long ttlMs) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(ttlMs, ChronoUnit.MILLIS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer("finsync")
            .subject(user.getId().toString())
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .claim("email", user.getEmail())
            .claim("role", user.getRole())
            .claim("tokenVersion", user.getTokenVersion())
            .build();
        String token = jwtEncoder.encode(
            JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                claims
            )
        ).getTokenValue();
        return new AuthResponse(token, "Bearer", expiresAt);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
