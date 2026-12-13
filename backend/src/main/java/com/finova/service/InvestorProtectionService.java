package com.finova.service;

import com.finova.dto.protection.ProtectionDtos.*;
import com.finova.entity.AiAssessmentAudit;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface InvestorProtectionService {

    ScamAnalysisResponse analyzeScam(Long userId, String text, Long documentId, MultipartFile file);
    List<ScamAnalysisResponse> getScamHistory(Long userId);

    MisinformationResponse checkMisinformation(Long userId, String text);
    MisinformationResponse flagMisinformation(Long userId, Long checkId, String note);
    List<MisinformationResponse> getMisinformationHistory(Long userId);

    FinfluencerResponse analyzeFinfluencer(Long userId, FinfluencerRequest request);
    List<FinfluencerResponse> getFinfluencerHistory(Long userId);

    List<MarketInstrumentDto> searchRiskInstruments(String query, String assetType);
    InvestmentRiskResponse analyzeInvestmentRisk(Long userId, String symbol);
    List<InvestmentRiskResponse> getRiskHistory(Long userId);

    List<AiAssessmentAudit> getAssessmentAudits(Long userId);
}
