package com.finova.service;

import com.finova.dto.protection.SecurityScanDtos.ScannerHealthStatusDto;
import com.finova.dto.protection.SecurityScanDtos.SecureImageScanResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface FileSecurityService {

    ScannerHealthStatusDto getScannerHealth();

    SecureImageScanResponse scanAndAnalyzeImage(Long userId, MultipartFile file, String optionalText);

    List<SecureImageScanResponse> getUserScanHistory(Long userId);

    SecureImageScanResponse getOwnedScan(Long userId, String scanId);
}
