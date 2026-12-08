package com.taskflow.service.impl;

import com.taskflow.dto.auth.ChangePasswordRequest;
import com.taskflow.dto.auth.UpdateProfileRequest;
import com.taskflow.dto.auth.UserProfileResponse;
import com.taskflow.dto.preference.UserPreferenceDto;
import com.taskflow.entity.User;
import com.taskflow.entity.UserPreference;
import com.taskflow.exception.BadRequestException;
import com.taskflow.exception.ConflictException;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.repository.UserPreferenceRepository;
import com.taskflow.repository.UserRepository;
import com.taskflow.service.UserProfileService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserProfileServiceImpl implements UserProfileService {

    private final UserRepository userRepository;
    private final UserPreferenceRepository preferenceRepository;
    private final PasswordEncoder passwordEncoder;

    public UserProfileServiceImpl(
        UserRepository userRepository,
        UserPreferenceRepository preferenceRepository,
        PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.preferenceRepository = preferenceRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(Long userId) {
        User user = getUserOrThrow(userId);
        return AuthServiceImpl.toProfileResponse(user);
    }

    @Override
    @Transactional
    public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = getUserOrThrow(userId);
        String normalizedEmail = request.email().trim().toLowerCase();

        userRepository.findByEmailIgnoreCase(normalizedEmail).ifPresent(existing -> {
            if (!existing.getId().equals(userId)) {
                throw new ConflictException("Email address is already in use by another account.");
            }
        });

        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setBio(request.bio() != null ? request.bio().trim() : null);
        if (request.timezone() != null && !request.timezone().isBlank()) {
            user.setTimezone(request.timezone().trim());
        }

        return AuthServiceImpl.toProfileResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = getUserOrThrow(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("New password must be different from your current password.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    @Override
    @Transactional
    public UserPreferenceDto getPreferences(Long userId) {
        UserPreference pref = getOrCreatePreferences(userId);
        return toDto(pref);
    }

    @Override
    @Transactional
    public UserPreferenceDto updatePreferences(Long userId, UserPreferenceDto request) {
        UserPreference pref = getOrCreatePreferences(userId);
        pref.setTheme(request.theme());
        pref.setDefaultDailyGoal(request.defaultDailyGoal());
        pref.setPomodoroWorkMinutes(request.pomodoroWorkMinutes());
        pref.setPomodoroShortBreakMinutes(request.pomodoroShortBreakMinutes());
        pref.setPomodoroLongBreakMinutes(request.pomodoroLongBreakMinutes());
        pref.setEmailRemindersEnabled(request.emailRemindersEnabled());
        pref.setInAppRemindersEnabled(request.inAppRemindersEnabled());
        pref.setMotivationalQuotesEnabled(request.motivationalQuotesEnabled());
        pref.setDefaultView(request.defaultView().trim());
        return toDto(preferenceRepository.save(pref));
    }

    private User getUserOrThrow(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private UserPreference getOrCreatePreferences(Long userId) {
        return preferenceRepository.findByUserId(userId).orElseGet(() -> {
            UserPreference pref = new UserPreference();
            pref.setUser(getUserOrThrow(userId));
            return preferenceRepository.save(pref);
        });
    }

    private static UserPreferenceDto toDto(UserPreference pref) {
        return new UserPreferenceDto(
            pref.getTheme(),
            pref.getDefaultDailyGoal(),
            pref.getPomodoroWorkMinutes(),
            pref.getPomodoroShortBreakMinutes(),
            pref.getPomodoroLongBreakMinutes(),
            pref.isEmailRemindersEnabled(),
            pref.isInAppRemindersEnabled(),
            pref.isMotivationalQuotesEnabled(),
            pref.getDefaultView()
        );
    }
}
