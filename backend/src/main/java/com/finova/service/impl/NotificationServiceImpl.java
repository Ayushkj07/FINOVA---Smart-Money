package com.finova.service.impl;

import com.finova.entity.*;
import com.finova.entity.enums.NotificationType;
import com.finova.exception.ResourceNotFoundException;
import com.finova.exception.UnauthorizedException;
import com.finova.repository.*;
import com.finova.service.EmailService;
import com.finova.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final UserPreferenceRepository preferenceRepository;
    private final SavingsGoalRepository savingsGoalRepository;
    private final LearningProgressRepository learningProgressRepository;
    private final EmailService emailService;

    @Autowired
    public NotificationServiceImpl(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            UserPreferenceRepository preferenceRepository,
            SavingsGoalRepository savingsGoalRepository,
            LearningProgressRepository learningProgressRepository,
            EmailService emailService) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.preferenceRepository = preferenceRepository;
        this.savingsGoalRepository = savingsGoalRepository;
        this.learningProgressRepository = learningProgressRepository;
        this.emailService = emailService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Notification> getNotifications(Long userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Notification> getUnreadNotifications(Long userId) {
        return notificationRepository.findByUserIdAndIsReadFalseOrderByCreatedAtDesc(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId);
    }

    @Override
    @Transactional
    public void markAsRead(Long userId, Long notificationId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + notificationId));

        if (!notification.getUser().getId().equals(userId)) {
            throw new UnauthorizedException("You are not authorized to update this notification");
        }

        notification.setIsRead(true);
        notificationRepository.save(notification);
    }

    @Override
    @Transactional
    public void markAllAsRead(Long userId) {
        List<Notification> unread = notificationRepository.findByUserIdAndIsReadFalseOrderByCreatedAtDesc(userId);
        for (Notification n : unread) {
            n.setIsRead(true);
        }
        notificationRepository.saveAll(unread);
    }

    @Override
    @Transactional
    public void createNotification(Long userId, String title, String message, NotificationType type, String actionUrl) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return;

        UserPreference pref = preferenceRepository.findByUserId(userId).orElse(null);
        boolean inAppEnabled = pref == null || Boolean.TRUE.equals(pref.getInAppAlerts());
        if (inAppEnabled) {
            Notification n = Notification.builder()
                    .user(user)
                    .title(title)
                    .message(message)
                    .type(type)
                    .actionUrl(actionUrl)
                    .isRead(false)
                    .build();
            notificationRepository.save(n);
        }

        if (pref != null && Boolean.TRUE.equals(pref.getEmailAlerts()) && emailService != null) {
            if (type == NotificationType.FRAUD_ALERT || type == NotificationType.GOAL_REMINDER || type == NotificationType.AWARENESS_ALERT) {
                emailService.sendAlertEmail(user.getEmail(), user.getFullName(), "FINOVA Alert: " + title, message);
            }
        }
    }

    @Override
    @Transactional
    public List<String> evaluateAndSendUserAlerts(Long userId) {
        UserPreference pref = preferenceRepository.findByUserId(userId).orElse(null);
        List<String> triggered = new ArrayList<>();

        if (pref == null || Boolean.TRUE.equals(pref.getGoalReminders())) {
            List<SavingsGoal> goals = savingsGoalRepository.findByUserIdOrderByTargetDateAsc(userId);
            LocalDate soon = LocalDate.now().plusDays(30);
            for (SavingsGoal g : goals) {
                BigDecimal current = g.getCurrentAmount() != null ? g.getCurrentAmount() : BigDecimal.ZERO;
                BigDecimal target = g.getTargetAmount() != null ? g.getTargetAmount() : BigDecimal.ZERO;
                if (target.compareTo(current) > 0 && g.getTargetDate() != null && !g.getTargetDate().isAfter(soon)) {
                    String msg = "Goal '" + g.getName() + "' is due on " + g.getTargetDate() + " with ₹" + target.subtract(current) + " remaining.";
                    createNotification(userId, "Upcoming Goal Deadline", msg, NotificationType.GOAL_REMINDER, "/goal-planner");
                    triggered.add(msg);
                    break;
                }
            }
        }

        if (pref == null || Boolean.TRUE.equals(pref.getLearningReminders())) {
            long completed = learningProgressRepository.countByUserIdAndStatus(userId, "COMPLETED");
            if (completed < 6) {
                String msg = "Continue your SEBI/NISM-aligned Investor Literacy track (" + completed + " module(s) completed).";
                createNotification(userId, "Learning Hub Progress Reminder", msg, NotificationType.LEARNING_REMINDER, "/learning-hub");
                triggered.add(msg);
            }
        }

        String awareness = "SEBI Reminder: Never pay upfront unlock fees or trust Telegram/WhatsApp assured-return tips. Verify intermediaries on sebi.gov.in.";
        createNotification(userId, "Investor Protection Tip", awareness, NotificationType.AWARENESS_ALERT, "/investor-awareness");
        triggered.add(awareness);
        return triggered;
    }
}
