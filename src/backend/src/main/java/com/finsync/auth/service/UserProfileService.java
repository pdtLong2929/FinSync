package com.finsync.auth.service;

import com.finsync.auth.entity.UserEntity;
import com.finsync.auth.repository.UserRepository;
import com.finsync.finance.dto.ApiDomainException;
import com.finsync.finance.service.FileSystemReceiptStorage;
import com.finsync.finance.service.ImageMediaSupport;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserProfileService {

    private static final long MAX_AVATAR_BYTES = 5L * 1024 * 1024;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileSystemReceiptStorage storage;

    public UserProfileService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        FileSystemReceiptStorage storage
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.storage = storage;
    }

    public record UserProfileResponse(
        String id,
        String email,
        String displayName,
        String phoneNumber,
        String defaultCurrency,
        String timeZone,
        boolean hasAvatar,
        String role,
        String status,
        Instant createdAt
    ) {
    }

    public record UpdateProfileRequest(
        @NotBlank @Size(max = 50) String displayName,
        @Size(max = 32) String phoneNumber,
        @NotBlank String defaultCurrency
    ) {
    }

    public record ChangePasswordRequest(
        @NotBlank String currentPassword,
        @NotBlank String newPassword
    ) {
    }

    public record AvatarDownload(byte[] content, String contentType) {
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(Long userId) {
        return toResponse(requireActiveUser(userId));
    }

    @Transactional
    public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
        UserEntity user = requireActiveUser(userId);
        String name = request.displayName().trim();
        if (name.isEmpty() || name.length() > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Display name must be 1 to 50 characters.");
        }
        String phone = request.phoneNumber() == null ? null : request.phoneNumber().trim();
        if (phone != null && phone.isEmpty()) {
            phone = null;
        }
        String currency = request.defaultCurrency().trim().toUpperCase(Locale.ROOT);
        if (!"VND".equals(currency) && !"USD".equals(currency)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Default currency must be VND or USD.");
        }
        user.updateProfile(name, phone, currency, Instant.now());
        userRepository.save(user);
        return toResponse(user);
    }

    @Transactional
    public UserProfileResponse uploadAvatar(Long userId, MultipartFile file) {
        UserEntity user = requireActiveUser(userId);
        if (file == null || file.isEmpty() || file.getSize() > MAX_AVATAR_BYTES) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "File size exceeds 5MB limit. Please choose a smaller JPEG, PNG, or WebP image."
            );
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Avatar file could not be read.", ex);
        }
        if (content.length == 0 || content.length > MAX_AVATAR_BYTES) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "File size exceeds 5MB limit. Please choose a smaller JPEG, PNG, or WebP image."
            );
        }
        ImageMediaSupport.detectContentType(
            content,
            "Only valid PNG, JPEG, or WebP avatar images are supported."
        );
        String previousKey = user.getAvatarStorageKey();
        String newKey = "avatars/" + userId + "/" + UUID.randomUUID();
        try {
            storage.write(newKey, content);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save avatar image.", ex);
        }
        user.updateAvatarStorageKey(newKey, Instant.now());
        userRepository.save(user);
        if (previousKey != null && !previousKey.isBlank()) {
            try {
                storage.delete(previousKey);
            } catch (IOException ignored) {
            }
        }
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public AvatarDownload downloadAvatar(Long userId) {
        UserEntity user = requireActiveUser(userId);
        if (user.getAvatarStorageKey() == null || user.getAvatarStorageKey().isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Avatar not found.");
        }
        try {
            byte[] content = storage.read(user.getAvatarStorageKey());
            String contentType = ImageMediaSupport.detectContentType(content, "Stored avatar is invalid.");
            return new AvatarDownload(content, contentType);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Avatar not found.", ex);
        }
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        UserEntity user = requireActiveUser(userId);
        if (user.getPasswordHash() == null
            || request.currentPassword().getBytes(StandardCharsets.UTF_8).length > 72
            || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiDomainException(
                HttpStatus.BAD_REQUEST,
                "INVALID_CURRENT_PASSWORD",
                "Current password does not match our records."
            );
        }
        String newPw = request.newPassword();
        if (newPw.length() < 8
            || newPw.getBytes(StandardCharsets.UTF_8).length > 72
            || !newPw.chars().anyMatch(Character::isDigit)
            || !newPw.chars().anyMatch(Character::isUpperCase)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "New password must be at least 8 characters and include at least 1 digit and 1 uppercase letter."
            );
        }
        user.changePassword(passwordEncoder.encode(newPw), Instant.now());
        userRepository.save(user);
    }

    private UserEntity requireActiveUser(Long userId) {
        UserEntity user = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found."));
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new ApiDomainException(
                HttpStatus.FORBIDDEN,
                "ACCOUNT_LOCKED",
                "Your account has been locked. Please contact support@finsync.app."
            );
        }
        return user;
    }

    private static UserProfileResponse toResponse(UserEntity user) {
        return new UserProfileResponse(
            user.getId().toString(),
            user.getEmail(),
            user.getDisplayName(),
            user.getPhoneNumber(),
            user.getDefaultCurrency(),
            user.getTimeZone(),
            user.getAvatarStorageKey() != null && !user.getAvatarStorageKey().isBlank(),
            user.getRole(),
            user.getStatus(),
            user.getCreatedAt()
        );
    }
}
