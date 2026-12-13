package com.finova.service;

import com.finova.dto.protection.ProtectionDtos.UserReportRequest;
import com.finova.dto.protection.ProtectionDtos.UserReportResponse;

import java.util.List;

public interface UserReportService {
    UserReportResponse submitReport(Long userId, UserReportRequest request);
    List<UserReportResponse> getMyReports(Long userId);
}
