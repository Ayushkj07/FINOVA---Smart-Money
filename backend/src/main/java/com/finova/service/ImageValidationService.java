package com.finova.service;

import com.finova.dto.protection.SecurityScanDtos.StructuralCheckSummaryDto;

public interface ImageValidationService {

    record ImageValidationOutcome(
            boolean passed,
            boolean suspicious,
            String failureReason,
            String canonicalMimeType,
            String canonicalFormat,
            byte[] sanitizedBytes,
            String sanitizedMimeType,
            StructuralCheckSummaryDto summary
    ) {}

    boolean isAllowedImageExtension(String extension);

    ImageValidationOutcome validateAndSanitize(
            String originalFilename,
            String declaredMimeType,
            byte[] rawBytes
    );
}
