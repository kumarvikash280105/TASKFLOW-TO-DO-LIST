package com.taskflow.controller;

import com.taskflow.dto.auth.ChangePasswordRequest;
import com.taskflow.dto.auth.UpdateProfileRequest;
import com.taskflow.dto.auth.UserProfileResponse;
import com.taskflow.dto.common.MessageResponse;
import com.taskflow.dto.preference.UserPreferenceDto;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.UserProfileService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
public class UserProfileController {

    private final UserProfileService userProfileService;

    public UserProfileController(UserProfileService userProfileService) {
        this.userProfileService = userProfileService;
    }

    @GetMapping
    public ResponseEntity<UserProfileResponse> getProfile() {
        return ResponseEntity.ok(userProfileService.getProfile(SecurityUtils.getCurrentUserId()));
    }

    @PutMapping
    public ResponseEntity<UserProfileResponse> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(userProfileService.updateProfile(SecurityUtils.getCurrentUserId(), request));
    }

    @PutMapping("/password")
    public ResponseEntity<MessageResponse> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        userProfileService.changePassword(SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(new MessageResponse("Password updated successfully."));
    }

    @GetMapping("/preferences")
    public ResponseEntity<UserPreferenceDto> getPreferences() {
        return ResponseEntity.ok(userProfileService.getPreferences(SecurityUtils.getCurrentUserId()));
    }

    @PutMapping("/preferences")
    public ResponseEntity<UserPreferenceDto> updatePreferences(@Valid @RequestBody UserPreferenceDto request) {
        return ResponseEntity.ok(userProfileService.updatePreferences(SecurityUtils.getCurrentUserId(), request));
    }
}
