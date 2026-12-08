package com.taskflow.service.impl;

import com.taskflow.config.AppProperties;
import com.taskflow.dto.auth.*;
import com.taskflow.entity.*;
import com.taskflow.entity.enums.NotificationType;
import com.taskflow.exception.BadRequestException;
import com.taskflow.exception.ConflictException;
import com.taskflow.exception.UnauthorizedException;
import com.taskflow.notification.EmailNotificationService;
import com.taskflow.repository.*;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private record DefaultCategorySeed(String name, String color, String icon, String description) {}

    private static final List<DefaultCategorySeed> DEFAULT_CATEGORIES = List.of(
        new DefaultCategorySeed("Personal", "#6366f1", "bi-person-heart", "Personal errands and life admin"),
        new DefaultCategorySeed("Education", "#0ea5e9", "bi-mortarboard", "Courses, study sessions, and assignments"),
        new DefaultCategorySeed("Office", "#f59e0b", "bi-briefcase", "Workplace tasks, meetings, and deliverables"),
        new DefaultCategorySeed("Development", "#10b981", "bi-code-slash", "Software engineering, builds, and reviews"),
        new DefaultCategorySeed("Health", "#ef4444", "bi-heart-pulse", "Workouts, wellness, and medical checkups"),
        new DefaultCategorySeed("Shopping", "#ec4899", "bi-bag-check", "Groceries, gear, and purchases"),
        new DefaultCategorySeed("Travel", "#14b8a6", "bi-airplane", "Trips, bookings, and packing lists"),
        new DefaultCategorySeed("Others", "#64748b", "bi-grid", "Miscellaneous tasks")
    );

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final UserPreferenceRepository preferenceRepository;
    private final DailyGoalRepository dailyGoalRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final EmailNotificationService emailNotificationService;
    private final AppProperties appProperties;

    public AuthServiceImpl(
        UserRepository userRepository,
        CategoryRepository categoryRepository,
        UserPreferenceRepository preferenceRepository,
        DailyGoalRepository dailyGoalRepository,
        NotificationRepository notificationRepository,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        SecurityContextRepository securityContextRepository,
        EmailNotificationService emailNotificationService,
        AppProperties appProperties
    ) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.preferenceRepository = preferenceRepository;
        this.dailyGoalRepository = dailyGoalRepository;
        this.notificationRepository = notificationRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.emailNotificationService = emailNotificationService;
        this.appProperties = appProperties;
    }

    @Override
    @Transactional
    public UserProfileResponse register(RegisterRequest request) {
        String normalizedUsername = request.username().trim();
        String normalizedEmail = request.email().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new ConflictException("Username is already taken.");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setUsername(normalizedUsername);
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setTimezone(request.timezone() != null && !request.timezone().isBlank() ? request.timezone().trim() : "UTC");
        user.setRole("ROLE_USER");
        user.setEnabled(true);
        User saved = userRepository.save(user);

        UserPreference preference = new UserPreference();
        preference.setUser(saved);
        preferenceRepository.save(preference);

        for (DefaultCategorySeed seed : DEFAULT_CATEGORIES) {
            Category category = new Category();
            category.setUser(saved);
            category.setName(seed.name());
            category.setColor(seed.color());
            category.setIcon(seed.icon());
            category.setDescription(seed.description());
            categoryRepository.save(category);
        }

        DailyGoal todayGoal = new DailyGoal();
        todayGoal.setUser(saved);
        todayGoal.setGoalDate(LocalDate.now());
        todayGoal.setTargetCount(5);
        todayGoal.setCompletedCount(0);
        todayGoal.setAchieved(false);
        dailyGoalRepository.save(todayGoal);

        Notification welcome = new Notification();
        welcome.setUser(saved);
        welcome.setTitle("Welcome to TaskFlow!");
        welcome.setMessage("Your personal workspace is ready. Create your first task or set today's goal.");
        welcome.setType(NotificationType.SYSTEM);
        welcome.setDedupKey("welcome-" + saved.getId());
        notificationRepository.save(welcome);

        return toProfileResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AuthSessionResponse login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.usernameOrEmail().trim(), request.password())
            );
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, httpRequest, httpResponse);

            Long userId = SecurityUtils.getCurrentUserId();
            User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("User account not found."));
            return new AuthSessionResponse(true, toProfileResponse(user));
        } catch (BadCredentialsException ex) {
            throw new UnauthorizedException("Invalid username/email or password.");
        }
    }

    @Override
    public void logout(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        securityContextRepository.saveContext(SecurityContextHolder.createEmptyContext(), httpRequest, httpResponse);
    }

    @Override
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String email = request.email().trim().toLowerCase();
        userRepository.findByEmailIgnoreCase(email).ifPresent(user -> {
            String token = UUID.randomUUID().toString().replace("-", "");
            user.setResetToken(token);
            user.setResetTokenExpiry(LocalDateTime.now().plusMinutes(30));
            userRepository.save(user);

            String resetLink = appProperties.getBaseUrl() + "/?resetToken=" + token;
            String body = "Hello " + user.getFullName() + ",\n\n"
                + "You requested a password reset for your TaskFlow account.\n"
                + "Use the link below (valid for 30 minutes) or enter token: " + token + "\n\n"
                + resetLink + "\n\n"
                + "If you did not request this, you can safely ignore this email.";

            emailNotificationService.sendEmail(user.getEmail(), "TaskFlow Password Reset", body);
            log.info("Password reset requested for user id={}", user.getId());
        });
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        User user = userRepository.findByResetToken(request.token().trim())
            .orElseThrow(() -> new BadRequestException("Invalid or expired password reset token."));

        if (user.getResetTokenExpiry() == null || user.getResetTokenExpiry().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Password reset token has expired. Please request a new one.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setResetToken(null);
        user.setResetTokenExpiry(null);
        userRepository.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public AuthSessionResponse getCurrentSession() {
        if (!SecurityUtils.isAuthenticated()) {
            return new AuthSessionResponse(false, null);
        }
        Long userId = SecurityUtils.getCurrentUserId();
        return userRepository.findById(userId)
            .map(user -> new AuthSessionResponse(true, toProfileResponse(user)))
            .orElse(new AuthSessionResponse(false, null));
    }

    public static UserProfileResponse toProfileResponse(User user) {
        return new UserProfileResponse(
            user.getId(),
            user.getFullName(),
            user.getUsername(),
            user.getEmail(),
            user.getBio(),
            user.getTimezone(),
            user.getCreatedAt()
        );
    }
}
