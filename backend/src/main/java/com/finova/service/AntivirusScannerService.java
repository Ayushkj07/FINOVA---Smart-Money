package com.finova.service;

import com.finova.dto.protection.SecurityScanDtos.AntivirusStatus;
import com.finova.dto.protection.SecurityScanDtos.ScannerHealthStatusDto;

public interface AntivirusScannerService {

    record AntivirusScanResult(
            AntivirusStatus status,
            String detectedThreat,
            String scannerEngine,
            String detailMessage
    ) {}

    ScannerHealthStatusDto checkHealth();

    AntivirusScanResult scanBytes(byte[] content);
}
