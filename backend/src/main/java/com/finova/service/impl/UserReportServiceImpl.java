package com.finova.service.impl;

import com.finova.dto.protection.ProtectionDtos.UserReportRequest;
import com.finova.dto.protection.ProtectionDtos.UserReportResponse;
import com.finova.entity.UploadedDocument;
import com.finova.entity.User;
import com.finova.entity.UserReport;
import com.finova.entity.enums.NotificationType;
import com.finova.exception.BadRequestException;
import com.finova.exception.ResourceNotFoundException;
import com.finova.repository.UserReportRepository;
import com.finova.repository.UserRepository;
import com.finova.service.DocumentStorageService;
import com.finova.service.NotificationService;
import com.finova.service.UserReportService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class UserReportServiceImpl implements UserReportService {

    private final UserReportRepository userReportRepository;
    private final UserRepository userRepository;
    private final DocumentStorageService documentStorageService;
    private final NotificationService notificationService;

    public UserReportServiceImpl(UserReportRepository userReportRepository,
                                 UserRepository userRepository,
                                 DocumentStorageService documentStorageService,
                                 NotificationService notificationService) {
        this.userReportRepository = userReportRepository;
        this.userRepository = userRepository;
        this.documentStorageService = documentStorageService;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional
    public UserReportResponse submitReport(Long userId, UserReportRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()
                || request.description() == null || request.description().isBlank()) {
            throw new BadRequestException("Report title and description are required.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        UploadedDocument doc = null;
        if (request.documentId() != null) {
            doc = documentStorageService.getOwnedDocument(userId, request.documentId());
        }

        String category = (request.reportCategory() != null && !request.reportCategory().isBlank())
                ? request.reportCategory().trim().toUpperCase(Locale.ROOT)
                : "SCAM_SCHEME";

        UserReport report = new UserReport();
        report.setUser(user);
        report.setReportCategory(category);
        report.setReferenceType(request.referenceType());
        report.setReferenceId(request.referenceId());
        report.setDocument(doc);
        report.setTitle(request.title().trim());
        report.setDescription(request.description().trim());
        report.setSuspectedEntity(request.suspectedEntity());
        report.setSuspectedContactOrUrl(request.suspectedContactOrUrl());
        report.setStatus("SUBMITTED");

        UserReport saved = userReportRepository.save(report);

        notificationService.createNotification(
                userId,
                "Report Received: " + saved.getTitle(),
                "Your " + category.replace('_', ' ').toLowerCase(Locale.ROOT) + " report (#" + saved.getId() + ") has been logged for administrative review.",
                NotificationType.AWARENESS_ALERT,
                "/investor-protection/report"
        );

        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserReportResponse> getMyReports(Long userId) {
        return userReportRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    public static UserReportResponse mapToResponse(UserReport r) {
        return new UserReportResponse(
                r.getId(),
                r.getReportCategory(),
                r.getReferenceType(),
                r.getReferenceId(),
                r.getDocument() != null ? r.getDocument().getId() : null,
                r.getTitle(),
                r.getDescription(),
                r.getSuspectedEntity(),
                r.getSuspectedContactOrUrl(),
                r.getStatus(),
                r.getAdminNotes(),
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }

    private UserReportResponse toResponse(UserReport r) {
        return mapToResponse(r);
    }
}
