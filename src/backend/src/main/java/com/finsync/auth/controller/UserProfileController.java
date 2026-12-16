package com.finsync.auth.controller;

import com.finsync.auth.service.UserProfileService;
import com.finsync.auth.service.UserProfileService.AvatarDownload;
import com.finsync.auth.service.UserProfileService.ChangePasswordRequest;
import com.finsync.auth.service.UserProfileService.UpdateProfileRequest;
import com.finsync.auth.service.UserProfileService.UserProfileResponse;
import com.finsync.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/v1/users/me")
public class UserProfileController {

    private final UserProfileService profileService;

    public UserProfileController(UserProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    @Operation(operationId = "getMyProfile")
    public ResponseEntity<UserProfileResponse> getProfile() {
        return ResponseEntity.ok(profileService.getProfile(CurrentUser.currentUserId()));
    }

    @PutMapping
    @Operation(operationId = "updateMyProfile")
    public ResponseEntity<UserProfileResponse> updateProfile(
        @Valid @RequestBody UpdateProfileRequest request
    ) {
        return ResponseEntity.ok(profileService.updateProfile(CurrentUser.currentUserId(), request));
    }

    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(operationId = "uploadMyAvatar")
    public ResponseEntity<UserProfileResponse> uploadAvatar(@RequestPart("file") MultipartFile file) {
        return ResponseEntity.ok(profileService.uploadAvatar(CurrentUser.currentUserId(), file));
    }

    @GetMapping("/avatar")
    @Operation(operationId = "downloadMyAvatar")
    public ResponseEntity<byte[]> downloadAvatar() {
        AvatarDownload download = profileService.downloadAvatar(CurrentUser.currentUserId());
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(download.contentType()))
            .body(download.content());
    }

    @PostMapping("/change-password")
    @Operation(operationId = "changeMyPassword")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        profileService.changePassword(CurrentUser.currentUserId(), request);
        return ResponseEntity.noContent().build();
    }
}
