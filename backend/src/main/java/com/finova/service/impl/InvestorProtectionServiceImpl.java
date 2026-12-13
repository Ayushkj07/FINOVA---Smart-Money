package com.finova.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.dto.protection.ProtectionDtos.*;
import com.finova.entity.*;
import com.finova.entity.enums.NotificationType;
import com.finova.exception.BadRequestException;
import com.finova.exception.ResourceNotFoundException;
import com.finova.repository.*;
import com.finova.service.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class InvestorProtectionServiceImpl implements InvestorProtectionService {

    private static final String SCAM_DISCLAIMER =
            "AI-assisted risk indicators are for investor education and preliminary screening only. They do not prove fraud or substitute for official verification with SEBI, RBI, or cybercrime authorities.";
    private static final String RISK_DISCLAIMER =
            "Historical volatility and drawdown reflect past sample/recorded price behavior and do not predict or guarantee future returns. This is an educational analysis, not personalized buy/sell advice.";
    private static final String FINFLUENCER_REG_NOTE =
            "FINOVA does not verify SEBI registration automatically from social media URLs or handles. Verify any Research Analyst (RA) or Investment Adviser (IA) on SEBI's official registered intermediaries portal before acting.";

    private final ScamAnalysisRepository scamAnalysisRepository;
    private final MisinformationCheckRepository misinformationCheckRepository;
    private final InfluencerAnalysisRepository influencerAnalysisRepository;
    private final InvestmentRiskReportRepository investmentRiskReportRepository;
    private final UserReportRepository userReportRepository;
    private final AiAssessmentAuditRepository auditRepository;
    private final UserPreferenceRepository userPreferenceRepository;
    private final UserRepository userRepository;
    private final AiGatewayService aiGatewayService;
    private final DocumentStorageService documentStorageService;
    private final MarketDataProvider marketDataProvider;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public InvestorProtectionServiceImpl(
            ScamAnalysisRepository scamAnalysisRepository,
            MisinformationCheckRepository misinformationCheckRepository,
            InfluencerAnalysisRepository influencerAnalysisRepository,
            InvestmentRiskReportRepository investmentRiskReportRepository,
            UserReportRepository userReportRepository,
            AiAssessmentAuditRepository auditRepository,
            UserPreferenceRepository userPreferenceRepository,
            UserRepository userRepository,
            AiGatewayService aiGatewayService,
            DocumentStorageService documentStorageService,
            MarketDataProvider marketDataProvider,
            NotificationService notificationService) {
        this.scamAnalysisRepository = scamAnalysisRepository;
        this.misinformationCheckRepository = misinformationCheckRepository;
        this.influencerAnalysisRepository = influencerAnalysisRepository;
        this.investmentRiskReportRepository = investmentRiskReportRepository;
        this.userReportRepository = userReportRepository;
        this.auditRepository = auditRepository;
        this.userPreferenceRepository = userPreferenceRepository;
        this.userRepository = userRepository;
        this.aiGatewayService = aiGatewayService;
        this.documentStorageService = documentStorageService;
        this.marketDataProvider = marketDataProvider;
        this.notificationService = notificationService;
    }

    // -------------------------------------------------------------------------
    // Feature 1: AI Investment Scam Detector
    // -------------------------------------------------------------------------

    @Override
    @Transactional
    public ScamAnalysisResponse analyzeScam(Long userId, String text, Long documentId, MultipartFile file) {
        User user = getUser(userId);
        UploadedDocument doc = null;
        String inputType = "TEXT";

        if (file != null && !file.isEmpty()) {
            doc = documentStorageService.storeAndExtract(userId, file);
            inputType = doc.getContentType().contains("pdf") ? "PDF" : (doc.getContentType().startsWith("image/") ? "IMAGE" : "TEXT");
        } else if (documentId != null) {
            doc = documentStorageService.getOwnedDocument(userId, documentId);
            inputType = doc.getContentType().contains("pdf") ? "PDF" : (doc.getContentType().startsWith("image/") ? "IMAGE" : "TEXT");
        }

        StringBuilder combined = new StringBuilder();
        if (text != null && !text.isBlank()) {
            combined.append(text.trim());
        }
        if (doc != null && doc.getExtractedText() != null && !doc.getExtractedText().isBlank()) {
            if (!combined.isEmpty()) combined.append("\n\n");
            combined.append(doc.getExtractedText().trim());
        }

        String content = combined.toString().trim();
        if (content.isBlank() && doc == null) {
            throw new BadRequestException("Provide suspicious message text or upload a JPG, PNG, PDF, or TXT file to analyze.");
        }

        boolean insufficient = content.length() < 15;
        List<EvidenceDto> evidence = new ArrayList<>();
        int score = 0;

        if (!insufficient) {
            score += matchRule(content, evidence, "GUARANTEED_RETURN", "CRITICAL",
                    "\\b(guaranteed\\s+(return|returns|profit|profits|income|payout)|\\d{2,4}%\\s+(profit|return|returns|gain)|100%\\s+(profit|safe|sure|guaranteed)|double\\s+your\\s+money|zero\\s+risk|risk[ -]?free|fixed\\s+(daily|weekly|monthly)\\s+(profit|return|income)|sure[ -]?shot\\s+call)\\b",
                    "Promises fixed, zero-risk, or guaranteed investment returns. SEBI prohibits registered intermediaries from promising assured returns in market-linked securities.",
                    35);

            score += matchRule(content, evidence, "IMPERSONATION", "CRITICAL",
                    "\\b(sebi\\s+(approved|certified|officer|director|chairman|vip|registered\\s+group)|rbi\\s+(officer|governor|clearance)|nse\\s+official\\s+group|bse\\s+insider|official\\s+(zerodha|groww|upstox|angel)\\s+vip)\\b",
                    "Appears to reference regulatory approval or institutional impersonation to build false authority.",
                    30);

            score += matchRule(content, evidence, "SUSPICIOUS_PAYMENT", "HIGH",
                    "\\b(send\\s+(money|amount|fee)|pay\\s+(via\\s+)?upi|personal\\s+(upi|bank\\s+account)|pay\\s+(registration|processing|tax|unlock)\\s+fee|usdt|crypto\\s+wallet|(telegram|whatsapp)\\s+(vip|premium|group|channel)|download\\s+apk)\\b",
                    "Requests off-platform transfers, upfront unlock/processing fees, APK installs, or personal UPI/crypto payments—a common pattern in advance-fee and pig-butchering scams.",
                    28);

            score += matchRule(content, evidence, "URGENCY", "MEDIUM",
                    "\\b(limited\\s+(slots|seats)|offer\\s+expires\\s+today|join\\s+immediately|act\\s+fast|only\\s+today|last\\s+chance|urgent\\s+deposit)\\b",
                    "Applies high-pressure urgency to discourage independent verification or cooling-off time.",
                    18);

            score += matchRule(content, evidence, "MANIPULATION", "MEDIUM",
                    "\\b(insider\\s+tip|operator\\s+stock|upper\\s+circuit\\s+confirm|pump\\s+and|secret\\s+formula|ai\\s+bot\\s+99%)\\b",
                    "Uses insider-tip or manipulative certainty claims incompatible with regulated market disclosure rules.",
                    20);
        }

        score = Math.min(100, score);
        String riskCategory = toRiskCategory(score);
        int confidence = insufficient ? 25 : Math.min(95, 55 + evidence.size() * 10);
        String analysisMode = "HYBRID_RULES";
        String summary;
        List<String> actions = new ArrayList<>();

        if (insufficient) {
            summary = doc != null && doc.getOcrMethod().contains("UNCONFIGURED")
                    ? "Image was securely uploaded, but OCR API (GEMINI_API_KEY) is not configured on this server and no accompanying text was entered. Paste the visible message text for a full evidence-backed scan."
                    : "Insufficient readable text was provided to assess fraud indicators reliably.";
            actions.add("Paste the full text or chat transcript shown in the screenshot so FINOVA can evaluate specific claims.");
            actions.add("Never transfer money or share OTP/UPI PINs before independently verifying the entity on SEBI/RBI portals.");
        } else {
            Optional<JsonNode> aiJson = aiGatewayService.generateStructuredJson(
                    userId,
                    "SCAM_DETECTOR",
                    "You are FINOVA's Investor Protection Analyst. Assess financial scam risk conservatively without claiming legal proof of fraud. Return JSON with fields: riskScore (int 0-100), confidenceScore (int 0-100), summary (string), recommendedActions (array of strings), aiIndicators (array of {type, severity, excerpt, explanation}).",
                    "Submitted content:\n" + content + "\nRule matches already observed: " + evidence.size(),
                    "riskScore", "summary", "recommendedActions"
            );

            if (aiJson.isPresent()) {
                JsonNode node = aiJson.get();
                analysisMode = "GEMINI_AI";
                int aiScore = Math.max(0, Math.min(100, node.path("riskScore").asInt(score)));
                score = Math.max(score, (score + aiScore) / 2);
                riskCategory = toRiskCategory(score);
                confidence = Math.max(40, Math.min(95, node.path("confidenceScore").asInt(confidence)));
                summary = node.path("summary").asText(buildScamSummary(score, riskCategory, evidence.size()));
                for (JsonNode act : node.path("recommendedActions")) {
                    if (!act.asText("").isBlank()) actions.add(act.asText());
                }
                for (JsonNode ind : node.path("aiIndicators")) {
                    String expl = ind.path("explanation").asText("");
                    if (!expl.isBlank()) {
                        evidence.add(new EvidenceDto(
                                ind.path("type").asText("AI_OBSERVATION"),
                                ind.path("severity").asText(riskCategory),
                                ind.path("excerpt").asText(""),
                                expl,
                                false
                        ));
                    }
                }
            } else {
                summary = buildScamSummary(score, riskCategory, evidence.size());
            }

            if (actions.isEmpty()) {
                actions.addAll(defaultScamActions(score));
            }
        }

        ScamAnalysis entity = new ScamAnalysis();
        entity.setUser(user);
        entity.setDocument(doc);
        entity.setInputType(inputType);
        entity.setSubmittedText(text);
        entity.setExtractedText(content);
        entity.setRiskScore(score);
        entity.setRiskCategory(riskCategory);
        entity.setConfidenceScore(confidence);
        entity.setInsufficientInformation(insufficient);
        entity.setSummary(summary);
        entity.setRecommendedActionsJson(writeJson(actions));
        entity.setAnalysisMode(analysisMode);
        entity.setDisclaimer(SCAM_DISCLAIMER);

        for (EvidenceDto ev : evidence) {
            ScamEvidence se = new ScamEvidence();
            se.setScamAnalysis(entity);
            se.setIndicatorType(ev.indicatorType());
            se.setSeverity(ev.severity());
            se.setMatchedExcerpt(ev.matchedExcerpt());
            se.setExplanation(ev.explanation());
            se.setIsVerifiedFact(ev.verifiedFact());
            entity.getEvidenceItems().add(se);
        }

        ScamAnalysis saved = scamAnalysisRepository.save(entity);
        aiGatewayService.recordAudit(userId, "SCAM_DETECTOR", analysisMode, Math.max(10, content.length() / 4),
                confidence, insufficient, "SUCCESS", "Risk " + riskCategory + " (" + score + "/100)");

        if (score >= 50 && isFraudAlertsEnabled(userId)) {
            notificationService.createNotification(
                    userId,
                    "Fraud Alert: " + riskCategory + " Risk Indicators Detected",
                    "Your recent scam check scored " + score + "/100 (" + evidence.size() + " warning signs). Avoid sending funds or credentials before verifying with SEBI/RBI.",
                    NotificationType.FRAUD_ALERT,
                    "/investor-protection/scam-detector"
            );
        }

        return toScamResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ScamAnalysisResponse> getScamHistory(Long userId) {
        return scamAnalysisRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toScamResponse)
                .toList();
    }

    // -------------------------------------------------------------------------
    // Feature 2: Financial Misinformation Detector
    // -------------------------------------------------------------------------

    @Override
    @Transactional
    public MisinformationResponse checkMisinformation(Long userId, String text) {
        if (text == null || text.isBlank()) {
            throw new BadRequestException("Enter a financial claim or news snippet to fact-check.");
        }
        User user = getUser(userId);
        String clean = text.trim();
        List<String> claims = Arrays.stream(clean.split("(?<=[.!?])\\s+|\\n+"))
                .map(String::trim)
                .filter(s -> s.length() >= 8)
                .limit(6)
                .toList();
        if (claims.isEmpty()) {
            claims = List.of(clean);
        }

        String lower = clean.toLowerCase(Locale.ROOT);
        List<SourceCitationDto> citations = new ArrayList<>();
        String verdict = "UNVERIFIED";
        int confidence = 40;
        boolean insufficient = clean.length() < 20;
        String explanation;
        String mode = "HYBRID_RULES";

        if (lower.contains("sebi") && (lower.contains("guarantee") || lower.contains("double") || lower.contains("approved group"))) {
            verdict = "FALSE";
            confidence = 92;
            insufficient = false;
            citations.add(new SourceCitationDto("SEBI", "SEBI Investor Awareness & Caution Notices", "https://investor.sebi.gov.in",
                    "SEBI does not approve WhatsApp/Telegram stock groups or guarantee market returns."));
            explanation = "SEBI never guarantees investment returns nor endorses private Telegram/WhatsApp advisory groups promising assured profits.";
        } else if (lower.contains("rbi") && (lower.contains("otp") || lower.contains("fee") || lower.contains("lottery") || lower.contains("blocked account"))) {
            verdict = "FALSE";
            confidence = 93;
            insufficient = false;
            citations.add(new SourceCitationDto("RBI", "RBI Kehta Hai — Public Awareness Against Fraud", "https://rbikehtahai.rbi.org.in",
                    "RBI never calls/messages individuals to collect OTPs, PINs, or processing fees to release funds."));
            explanation = "The Reserve Bank of India (RBI) explicitly warns that it never asks citizens for OTPs, bank credentials, or advance fees.";
        } else if (lower.contains("guaranteed") || lower.contains("zero risk") || lower.contains("risk-free stock") || lower.contains("fixed return in equity")) {
            verdict = "MISLEADING";
            confidence = 88;
            insufficient = false;
            citations.add(new SourceCitationDto("SEBI", "Standard Market Risk Disclosures", "https://www.sebi.gov.in",
                    "Equity stocks and market-linked mutual funds carry market risk and cannot legally promise fixed/zero-risk returns."));
            explanation = "Investments in stocks, equity mutual funds, and ETFs are subject to market risk; claims of guaranteed or zero-risk returns are misleading.";
        } else if (lower.contains("dicgc") && lower.contains("5 lakh")) {
            verdict = "VERIFIED";
            confidence = 90;
            insufficient = false;
            citations.add(new SourceCitationDto("RBI / DICGC", "Deposit Insurance Coverage Rules", "https://www.rbi.org.in",
                    "Eligible bank deposits in insured banks are covered up to INR 5,00,000 per depositor per bank."));
            explanation = "Under RBI/DICGC guidelines, eligible deposits in insured commercial and cooperative banks are insured up to ₹5,00,000 per depositor.";
        } else if (lower.contains("scores") && lower.contains("sebi")) {
            verdict = "VERIFIED";
            confidence = 91;
            insufficient = false;
            citations.add(new SourceCitationDto("SEBI", "SEBI SCORES Grievance Redressal Portal", "https://scores.sebi.gov.in",
                    "SCORES is SEBI's official online investor complaint redressal system."));
            explanation = "SEBI SCORES (https://scores.sebi.gov.in) is the official centralized grievance redressal portal for registered securities market disputes.";
        } else {
            Optional<JsonNode> aiJson = aiGatewayService.generateStructuredJson(
                    userId,
                    "MISINFORMATION_DETECTOR",
                    "You are FINOVA's Financial Fact-Checker aligned with Indian regulators (SEBI, RBI, NSE, BSE). CRITICAL RULE: Do NOT invent statistics, fake circulars, or unverified claims. If you cannot verify a claim against well-known public SEBI/RBI rules, set verdict='UNVERIFIED' and insufficientInformation=true. Return JSON: {verdict: 'VERIFIED'|'MISLEADING'|'FALSE'|'UNVERIFIED', confidenceScore: int, insufficientInformation: boolean, explanation: string, recommendedOfficialPortals: [{authority, title, url, relevanceNote}]}.",
                    "Claim text:\n" + clean,
                    "verdict", "confidenceScore", "explanation"
            );
            if (aiJson.isPresent()) {
                JsonNode n = aiJson.get();
                mode = "GEMINI_AI";
                verdict = n.path("verdict").asText("UNVERIFIED").toUpperCase(Locale.ROOT);
                if (!Set.of("VERIFIED", "MISLEADING", "FALSE", "UNVERIFIED").contains(verdict)) {
                    verdict = "UNVERIFIED";
                }
                confidence = Math.max(15, Math.min(92, n.path("confidenceScore").asInt(45)));
                insufficient = n.path("insufficientInformation").asBoolean(true);
                explanation = n.path("explanation").asText("Claim could not be conclusively verified against official regulatory notices.");
                for (JsonNode p : n.path("recommendedOfficialPortals")) {
                    String url = p.path("url").asText("");
                    if (url.startsWith("https://www.sebi.gov.in") || url.startsWith("https://investor.sebi.gov.in")
                            || url.startsWith("https://scores.sebi.gov.in") || url.startsWith("https://www.rbi.org.in")
                            || url.startsWith("https://rbikehtahai.rbi.org.in") || url.startsWith("https://www.nseindia.com")
                            || url.startsWith("https://www.bseindia.com")) {
                        citations.add(new SourceCitationDto(
                                p.path("authority").asText("Official Regulator"),
                                p.path("title").asText("Official Portal"),
                                url,
                                p.path("relevanceNote").asText("Verify directly on official regulatory portal.")
                        ));
                    }
                }
            } else {
                verdict = "UNVERIFIED";
                insufficient = true;
                confidence = 35;
                explanation = "No definitive match found in FINOVA's verified SEBI/RBI knowledge rules. Treat unverified financial claims cautiously and check official SEBI, RBI, NSE, or BSE announcements directly.";
            }

            if (citations.isEmpty()) {
                citations.add(new SourceCitationDto("SEBI", "SEBI Press Releases & Circulars", "https://www.sebi.gov.in",
                        "Check official circulars, registered intermediaries, and investor alerts."));
                citations.add(new SourceCitationDto("RBI", "RBI Official Notifications", "https://www.rbi.org.in",
                        "Verify banking, NBFC, and currency policy announcements."));
            }
        }

        MisinformationCheck mc = new MisinformationCheck();
        mc.setUser(user);
        mc.setInputText(clean);
        mc.setExtractedClaimsJson(writeJson(claims));
        mc.setVerdict(verdict);
        mc.setConfidenceScore(confidence);
        mc.setExplanation(explanation);
        mc.setSourceCitationsJson(writeJson(citations));
        mc.setInsufficientInformation(insufficient);
        mc.setAnalysisMode(mode);
        MisinformationCheck saved = misinformationCheckRepository.save(mc);

        aiGatewayService.recordAudit(userId, "MISINFORMATION_DETECTOR", mode, Math.max(10, clean.length() / 4),
                confidence, insufficient, "SUCCESS", verdict);

        return toMisinformationResponse(saved);
    }

    @Override
    @Transactional
    public MisinformationResponse flagMisinformation(Long userId, Long checkId, String note) {
        MisinformationCheck mc = misinformationCheckRepository.findByIdAndUserId(checkId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Misinformation check not found."));
        mc.setUserFlaggedIncorrect(true);
        mc.setUserFeedbackNote(note != null ? note.trim() : "User flagged assessment as potentially inaccurate.");
        MisinformationCheck saved = misinformationCheckRepository.save(mc);

        UserReport dispute = new UserReport();
        dispute.setUser(mc.getUser());
        dispute.setReportCategory("MISINFORMATION_DISPUTE");
        dispute.setReferenceType("MISINFORMATION_CHECK");
        dispute.setReferenceId(mc.getId());
        dispute.setTitle("Fact-check feedback on verdict: " + mc.getVerdict());
        dispute.setDescription("Claim: " + mc.getInputText() + "\nUser note: " + saved.getUserFeedbackNote());
        dispute.setStatus("SUBMITTED");
        userReportRepository.save(dispute);

        return toMisinformationResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MisinformationResponse> getMisinformationHistory(Long userId) {
        return misinformationCheckRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toMisinformationResponse)
                .toList();
    }

    // -------------------------------------------------------------------------
    // Feature 3: Finfluencer Credibility Checker
    // -------------------------------------------------------------------------

    @Override
    @Transactional
    public FinfluencerResponse analyzeFinfluencer(Long userId, FinfluencerRequest request) {
        if (request == null || request.copiedContent() == null || request.copiedContent().isBlank()) {
            throw new BadRequestException("Paste the finfluencer's post, recommendation, or transcript to analyze.");
        }
        User user = getUser(userId);
        String content = request.copiedContent().trim();
        String lower = content.toLowerCase(Locale.ROOT);

        List<String> unrealistic = new ArrayList<>();
        List<String> promo = new ArrayList<>();
        List<String> findings = new ArrayList<>();
        int riskScore = 10;

        if (lower.matches(".*\\b(100%|guaranteed|double|crorepati|sure shot|jackpot|multibagger confirm|zero loss)\\b.*")) {
            riskScore += 40;
            unrealistic.add("Contains unrealistic profit guarantee or certainty language incompatible with market risk.");
        }
        if (lower.matches(".*\\b(use code|promo|affiliate|sponsored|referral|link in bio|dm for paid|telegram vip|paid course)\\b.*")) {
            riskScore += 25;
            promo.add("Contains promotional, affiliate, or paid-channel funnel language requiring conflict-of-interest scrutiny.");
        }
        if (!lower.contains("sebi") && !lower.contains("risk") && !lower.contains("disclaimer") && content.length() > 30) {
            riskScore += 15;
            findings.add("Missing risk disclosure or conflict-of-interest disclaimer in copied recommendation.");
        }
        if (request.sourceUrl() != null && !request.sourceUrl().isBlank()) {
            findings.add("Source URL recorded (" + request.sourceUrl().trim() + "); content analyzed strictly from copied text.");
        }
        findings.addAll(unrealistic);
        findings.addAll(promo);

        riskScore = Math.min(100, riskScore);
        String rating = riskScore >= 65 ? "HIGH_RISK" : (riskScore >= 35 ? "CAUTION" : (content.length() < 20 ? "INSUFFICIENT_INFO" : "CREDIBLE"));
        int confidence = content.length() < 20 ? 30 : Math.min(90, 55 + findings.size() * 8);
        String mode = "HYBRID_RULES";
        String explanation = "Analyzed " + content.length() + " characters of copied guidance. "
                + (unrealistic.isEmpty() ? "No explicit guaranteed-profit phrases detected, " : "Detected unrealistic profit/certainty phrasing, ")
                + (promo.isEmpty() ? "and no obvious referral funnel markers." : "alongside promotional/paid-channel indicators.");

        Optional<JsonNode> aiJson = aiGatewayService.generateStructuredJson(
                userId,
                "FINFLUENCER_CHECKER",
                "Evaluate financial influencer content conservatively. NEVER claim to verify SEBI registration automatically. Return JSON: {credibilityRating: 'CREDIBLE'|'CAUTION'|'HIGH_RISK'|'INSUFFICIENT_INFO', riskScore: int, confidenceScore: int, explanation: string, extraFindings: [string]}.",
                "Handle: " + request.influencerHandle() + "\nURL: " + request.sourceUrl() + "\nContent:\n" + content,
                "credibilityRating", "riskScore", "explanation"
        );
        if (aiJson.isPresent()) {
            JsonNode n = aiJson.get();
            mode = "GEMINI_AI";
            riskScore = Math.max(riskScore, Math.min(100, (riskScore + n.path("riskScore").asInt(riskScore)) / 2));
            rating = riskScore >= 65 ? "HIGH_RISK" : (riskScore >= 35 ? "CAUTION" : n.path("credibilityRating").asText(rating));
            confidence = Math.max(35, Math.min(92, n.path("confidenceScore").asInt(confidence)));
            explanation = n.path("explanation").asText(explanation);
            for (JsonNode f : n.path("extraFindings")) {
                if (!f.asText("").isBlank()) findings.add(f.asText());
            }
        }

        InfluencerAnalysis ia = new InfluencerAnalysis();
        ia.setUser(user);
        ia.setSourceUrl(request.sourceUrl());
        ia.setInfluencerHandle(request.influencerHandle());
        ia.setCopiedContent(content);
        ia.setCredibilityRating(rating);
        ia.setRiskScore(riskScore);
        ia.setConfidenceScore(confidence);
        ia.setFindingsJson(writeJson(findings));
        ia.setPromotionalIndicatorsJson(writeJson(promo));
        ia.setUnrealisticClaimsJson(writeJson(unrealistic));
        ia.setRegistrationNote(FINFLUENCER_REG_NOTE);
        ia.setExplanation(explanation);
        ia.setAnalysisMode(mode);

        InfluencerAnalysis saved = influencerAnalysisRepository.save(ia);
        aiGatewayService.recordAudit(userId, "FINFLUENCER_CHECKER", mode, Math.max(10, content.length() / 4),
                confidence, "INSUFFICIENT_INFO".equals(rating), "SUCCESS", rating + " (" + riskScore + "/100)");

        return toFinfluencerResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinfluencerResponse> getFinfluencerHistory(Long userId) {
        return influencerAnalysisRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toFinfluencerResponse)
                .toList();
    }

    // -------------------------------------------------------------------------
    // Feature 4: Explainable Investment Risk Analyzer
    // -------------------------------------------------------------------------

    @Override
    public List<MarketInstrumentDto> searchRiskInstruments(String query, String assetType) {
        return marketDataProvider.listInstruments(query, assetType).stream()
                .map(i -> new MarketInstrumentDto(
                        i.symbol(), i.name(), i.assetType(), i.sector(),
                        i.currentPrice(), i.previousClose(), i.changePct(),
                        i.annualizedVolatilityPct(), i.maxDrawdownPct(),
                        i.concentrationNote(), i.dataSource(), i.sampleData()
                ))
                .toList();
    }

    @Override
    @Transactional
    public InvestmentRiskResponse analyzeInvestmentRisk(Long userId, String symbol) {
        User user = getUser(userId);
        MarketDataProvider.MarketInstrument inst = marketDataProvider.getInstrument(symbol)
                .orElseThrow(() -> new ResourceNotFoundException("Security symbol not found in supported dataset: " + symbol));

        double vol = inst.annualizedVolatilityPct().doubleValue();
        double dd = inst.maxDrawdownPct().doubleValue();
        int typeBase = switch (inst.assetType()) {
            case "ETF" -> 12;
            case "MUTUAL_FUND" -> 18;
            default -> 26;
        };
        int riskScore = (int) Math.min(95, Math.max(15, Math.round(typeBase + (vol * 1.4) + (dd * 1.1))));
        String category = riskScore >= 75 ? "VERY_HIGH" : (riskScore >= 52 ? "HIGH" : (riskScore >= 32 ? "MODERATE" : "LOW"));
        int confidence = inst.sampleData() ? 72 : 84;

        String methodology = "Risk Score (0–100) combines asset-class structure weight (ETF/Mutual Fund/Single Equity), "
                + "annualized 12-period return standard deviation (" + inst.annualizedVolatilityPct() + "%), "
                + "and peak-to-trough maximum historical drawdown (" + inst.maxDrawdownPct() + "%).";

        List<String> factors = new ArrayList<>();
        factors.add("Asset Type (" + inst.assetType() + "): " + inst.concentrationNote());
        factors.add("Historical Annualized Volatility: " + inst.annualizedVolatilityPct() + "% across recorded 12 periods.");
        factors.add("Historical Maximum Drawdown: -" + inst.maxDrawdownPct() + "% peak-to-trough decline observed in sample history.");
        factors.add("Past Volatility Disclaimer: Historical price dispersion does not guarantee future return range.");

        String explanation = String.format(
                "%s (%s) carries a %s educational risk score of %d/100 based on %.2f%% annualized volatility and %.2f%% historical max drawdown. %s",
                inst.name(), inst.symbol(), category.replace('_', ' '), riskScore,
                inst.annualizedVolatilityPct(), inst.maxDrawdownPct(), inst.concentrationNote()
        );

        Optional<String> aiExplain = aiGatewayService.generateText(
                userId,
                "INVESTMENT_RISK_ANALYZER",
                "Explain historical investment risk clearly for an Indian student/investor in 3 concise sentences. Distinguish historical volatility from future returns. Never predict prices or give buy/sell advice.",
                "Asset: " + inst.name() + " (" + inst.assetType() + ", Sector: " + inst.sector()
                        + "), Volatility: " + inst.annualizedVolatilityPct() + "%, Max Drawdown: " + inst.maxDrawdownPct()
                        + "%, Risk Score: " + riskScore + "/100 (" + category + ")."
        );
        if (aiExplain.isPresent()) {
            explanation = aiExplain.get();
        }

        List<HistoricalPointDto> series = inst.history().stream()
                .map(p -> new HistoricalPointDto(p.period(), p.price()))
                .toList();

        InvestmentRiskReport report = new InvestmentRiskReport();
        report.setUser(user);
        report.setSymbol(inst.symbol());
        report.setAssetName(inst.name());
        report.setAssetType(inst.assetType());
        report.setRiskScore(riskScore);
        report.setRiskCategory(category);
        report.setConfidenceScore(confidence);
        report.setVolatilityPct(inst.annualizedVolatilityPct());
        report.setMaxDrawdownPct(inst.maxDrawdownPct());
        report.setConcentrationNote(inst.concentrationNote());
        report.setDataSource(inst.dataSource());
        report.setIsSampleData(inst.sampleData());
        report.setMethodology(methodology);
        report.setExplanation(explanation);
        report.setHistoricalSeriesJson(writeJson(series));
        report.setRiskFactorsJson(writeJson(factors));

        InvestmentRiskReport saved = investmentRiskReportRepository.save(report);
        aiGatewayService.recordAudit(userId, "RISK_ANALYZER", aiExplain.isPresent() ? "GEMINI_AI" : "HYBRID_RULES",
                120, confidence, false, "SUCCESS", inst.symbol() + " -> " + category);

        return toRiskResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvestmentRiskResponse> getRiskHistory(Long userId) {
        return investmentRiskReportRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toRiskResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiAssessmentAudit> getAssessmentAudits(Long userId) {
        return auditRepository.findTop20ByUserIdOrderByCreatedAtDesc(userId);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private int matchRule(String text, List<EvidenceDto> out, String type, String severity,
                          String regex, String explanation, int weight) {
        Pattern pattern = Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            int start = Math.max(0, matcher.start() - 25);
            int end = Math.min(text.length(), matcher.end() + 25);
            String excerpt = text.substring(start, end).replaceAll("\\s+", " ").trim();
            out.add(new EvidenceDto(type, severity, excerpt, explanation, true));
            return weight;
        }
        return 0;
    }

    private String toRiskCategory(int score) {
        if (score >= 75) return "CRITICAL";
        if (score >= 50) return "HIGH";
        if (score >= 25) return "MEDIUM";
        return "LOW";
    }

    private String buildScamSummary(int score, String category, int count) {
        return String.format(
                "Detected %d fraud-risk indicator(s) producing a %s risk score of %d/100. Review each matched excerpt below and verify independently before taking any financial action.",
                count, category, score
        );
    }

    private List<String> defaultScamActions(int score) {
        if (score >= 50) {
            return List.of(
                    "Do not transfer money, pay processing fees, or share OTP/UPI PINs.",
                    "Verify the entity's SEBI/RBI registration directly on https://www.sebi.gov.in or https://www.rbi.org.in.",
                    "If money was already transferred, report immediately at https://cybercrime.gov.in or dial 1930.",
                    "Submit this incident via FINOVA Scam Reporting so admins can track fraud patterns."
            );
        }
        return List.of(
                "Cross-check all claims and advisor credentials on official SEBI/RBI portals.",
                "Never rely solely on screenshots or social media testimonials."
        );
    }

    private boolean isFraudAlertsEnabled(Long userId) {
        return userPreferenceRepository.findByUserId(userId)
                .map(p -> Boolean.TRUE.equals(p.getFraudAlerts()) && Boolean.TRUE.equals(p.getInAppAlerts()))
                .orElse(true);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }

    private <T> List<T> readJsonList(String json, TypeReference<List<T>> ref) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, ref);
        } catch (Exception e) {
            return List.of();
        }
    }

    private ScamAnalysisResponse toScamResponse(ScamAnalysis a) {
        List<EvidenceDto> ev = a.getEvidenceItems().stream()
                .map(e -> new EvidenceDto(e.getIndicatorType(), e.getSeverity(), e.getMatchedExcerpt(),
                        e.getExplanation(), Boolean.TRUE.equals(e.getIsVerifiedFact())))
                .toList();
        return new ScamAnalysisResponse(
                a.getId(),
                a.getDocument() != null ? a.getDocument().getId() : null,
                a.getInputType(),
                a.getExtractedText(),
                a.getRiskScore(),
                a.getRiskCategory(),
                a.getConfidenceScore(),
                Boolean.TRUE.equals(a.getInsufficientInformation()),
                a.getSummary(),
                ev,
                readJsonList(a.getRecommendedActionsJson(), new TypeReference<>() {}),
                a.getAnalysisMode(),
                a.getDisclaimer(),
                a.getCreatedAt()
        );
    }

    private MisinformationResponse toMisinformationResponse(MisinformationCheck m) {
        return new MisinformationResponse(
                m.getId(),
                m.getInputText(),
                readJsonList(m.getExtractedClaimsJson(), new TypeReference<>() {}),
                m.getVerdict(),
                m.getConfidenceScore(),
                m.getExplanation(),
                readJsonList(m.getSourceCitationsJson(), new TypeReference<>() {}),
                Boolean.TRUE.equals(m.getInsufficientInformation()),
                m.getAnalysisMode(),
                Boolean.TRUE.equals(m.getUserFlaggedIncorrect()),
                m.getUserFeedbackNote(),
                m.getCreatedAt()
        );
    }

    private FinfluencerResponse toFinfluencerResponse(InfluencerAnalysis a) {
        return new FinfluencerResponse(
                a.getId(),
                a.getSourceUrl(),
                a.getInfluencerHandle(),
                a.getCredibilityRating(),
                a.getRiskScore(),
                a.getConfidenceScore(),
                readJsonList(a.getFindingsJson(), new TypeReference<>() {}),
                readJsonList(a.getPromotionalIndicatorsJson(), new TypeReference<>() {}),
                readJsonList(a.getUnrealisticClaimsJson(), new TypeReference<>() {}),
                a.getRegistrationNote(),
                a.getExplanation(),
                a.getAnalysisMode(),
                a.getCreatedAt()
        );
    }

    private InvestmentRiskResponse toRiskResponse(InvestmentRiskReport r) {
        return new InvestmentRiskResponse(
                r.getId(),
                r.getSymbol(),
                r.getAssetName(),
                r.getAssetType(),
                r.getRiskScore(),
                r.getRiskCategory(),
                r.getConfidenceScore(),
                r.getVolatilityPct(),
                r.getMaxDrawdownPct(),
                r.getConcentrationNote(),
                r.getDataSource(),
                Boolean.TRUE.equals(r.getIsSampleData()),
                r.getMethodology(),
                r.getExplanation(),
                readJsonList(r.getHistoricalSeriesJson(), new TypeReference<>() {}),
                readJsonList(r.getRiskFactorsJson(), new TypeReference<>() {}),
                RISK_DISCLAIMER,
                r.getCreatedAt()
        );
    }
}
