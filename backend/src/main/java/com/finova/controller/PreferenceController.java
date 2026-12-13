package com.finova.controller;

import com.finova.entity.User;
import com.finova.entity.UserPreference;
import com.finova.entity.UserProfile;
import com.finova.exception.ResourceNotFoundException;
import com.finova.repository.UserPreferenceRepository;
import com.finova.repository.UserProfileRepository;
import com.finova.repository.UserRepository;
import com.finova.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api/preferences")
@Tag(name = "User Preferences", description = "Language (EN/HI/MR), AI learning difficulty, and notification preferences")
public class PreferenceController {

    private final UserPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;

    public PreferenceController(UserPreferenceRepository preferenceRepository,
                                UserRepository userRepository,
                                UserProfileRepository userProfileRepository) {
        this.preferenceRepository = preferenceRepository;
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
    }

    public record PreferenceDto(
            String language,
            String aiLearningLevel,
            boolean inAppAlerts,
            boolean emailAlerts,
            boolean fraudAlerts,
            boolean goalReminders,
            boolean learningReminders
    ) {}

    @GetMapping
    @Transactional
    @Operation(summary = "Get current user's language and notification preferences")
    public ResponseEntity<PreferenceDto> getPreferences(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        UserPreference pref = getOrCreate(userPrincipal.getId());
        return ResponseEntity.ok(toDto(pref));
    }

    @PutMapping
    @Transactional
    @Operation(summary = "Update user's language (en/hi/mr), learning difficulty, and alert settings")
    public ResponseEntity<PreferenceDto> updatePreferences(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody PreferenceDto req) {
        UserPreference pref = getOrCreate(userPrincipal.getId());
        if (req.language() != null) {
            String lang = req.language().trim().toLowerCase(Locale.ROOT);
            if (Set.of("en", "hi", "mr").contains(lang)) {
                pref.setLanguage(lang);
            }
        }
        if (req.aiLearningLevel() != null) {
            String lvl = req.aiLearningLevel().trim().toUpperCase(Locale.ROOT);
            if (Set.of("BEGINNER", "INTERMEDIATE", "ADVANCED").contains(lvl)) {
                pref.setAiLearningLevel(lvl);
            }
        }
        pref.setInAppAlerts(req.inAppAlerts());
        pref.setEmailAlerts(req.emailAlerts());
        pref.setFraudAlerts(req.fraudAlerts());
        pref.setGoalReminders(req.goalReminders());
        pref.setLearningReminders(req.learningReminders());
        UserPreference saved = preferenceRepository.save(pref);

        User user = pref.getUser();
        UserProfile profile = user.getProfile();
        if (profile != null) {
            profile.setNotificationEmailEnabled(req.emailAlerts());
            profile.setNotificationInAppEnabled(req.inAppAlerts());
            userProfileRepository.save(profile);
        }
        return ResponseEntity.ok(toDto(saved));
    }

    private UserPreference getOrCreate(Long userId) {
        return preferenceRepository.findByUserId(userId).orElseGet(() -> {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));
            UserPreference created = new UserPreference();
            created.setUser(user);
            return preferenceRepository.save(created);
        });
    }

    private PreferenceDto toDto(UserPreference p) {
        return new PreferenceDto(
                p.getLanguage(),
                p.getAiLearningLevel(),
                Boolean.TRUE.equals(p.getInAppAlerts()),
                Boolean.TRUE.equals(p.getEmailAlerts()),
                Boolean.TRUE.equals(p.getFraudAlerts()),
                Boolean.TRUE.equals(p.getGoalReminders()),
                Boolean.TRUE.equals(p.getLearningReminders())
        );
    }
}
