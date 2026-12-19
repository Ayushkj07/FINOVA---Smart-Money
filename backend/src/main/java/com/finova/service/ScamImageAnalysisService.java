package com.finova.service;

import com.finova.dto.protection.SecurityScanDtos.GeminiImageScamResultDto;

public interface ScamImageAnalysisService {

    GeminiImageScamResultDto analyzeVerifiedSafeImage(
            Long userId,
            byte[] sanitizedImageBytes,
            String sanitizedMimeType,
            String optionalUserNote
    );
}
