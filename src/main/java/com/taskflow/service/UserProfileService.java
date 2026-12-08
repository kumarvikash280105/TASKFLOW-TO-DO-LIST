package com.taskflow.service;

import com.taskflow.dto.auth.ChangePasswordRequest;
import com.taskflow.dto.auth.UpdateProfileRequest;
import com.taskflow.dto.auth.UserProfileResponse;
import com.taskflow.dto.preference.UserPreferenceDto;

public interface UserProfileService {

    UserProfileResponse getProfile(Long userId);

    UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request);

    void changePassword(Long userId, ChangePasswordRequest request);

    UserPreferenceDto getPreferences(Long userId);

    UserPreferenceDto updatePreferences(Long userId, UserPreferenceDto request);
}
