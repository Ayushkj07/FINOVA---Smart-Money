package com.finova;

import com.finova.dto.education.EducationDtos.*;
import com.finova.dto.intelligence.IntelligenceDtos.*;
import com.finova.dto.protection.ProtectionDtos.*;
import com.finova.entity.Role;
import com.finova.entity.SavingsGoal;
import com.finova.entity.UploadedDocument;
import com.finova.entity.User;
import com.finova.entity.enums.RoleType;
import com.finova.exception.BadRequestException;
import com.finova.exception.ResourceNotFoundException;
import com.finova.repository.RoleRepository;
import com.finova.repository.SavingsGoalRepository;
import com.finova.repository.UserRepository;
import com.finova.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
public class Finova2FeatureSuiteTest {

    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private SavingsGoalRepository savingsGoalRepository;
    @Autowired private DocumentStorageService documentStorageService;
    @Autowired private InvestorProtectionService protectionService;
    @Autowired private EducationService educationService;
    @Autowired private VirtualTradingService tradingService;
    @Autowired private IntelligenceService intelligenceService;
    @Autowired private UserReportService userReportService;
    @Autowired private NotificationService notificationService;
    @Autowired private MockMvc mockMvc;

    private User student1;
    private User student2;

    @BeforeEach
    void initUsers() {
        Role studentRole = roleRepository.findByName(RoleType.ROLE_STUDENT)
                .orElseGet(() -> roleRepository.save(Role.builder().name(RoleType.ROLE_STUDENT).description("Student").build()));

        String suffix = String.valueOf(System.nanoTime());
        student1 = User.builder()
                .email("finova2-s1-" + suffix + "@edu.in")
                .fullName("Aarav Sharma")
                .password("hashed")
                .isActive(true)
                .isVerified(true)
                .accountStatus("ACTIVE")
                .roles(new HashSet<>(Set.of(studentRole)))
                .build();
        student1 = userRepository.save(student1);

        student2 = User.builder()
                .email("finova2-s2-" + suffix + "@edu.in")
                .fullName("Priya Patel")
                .password("hashed")
                .isActive(true)
                .isVerified(true)
                .accountStatus("ACTIVE")
                .roles(new HashSet<>(Set.of(studentRole)))
                .build();
        student2 = userRepository.save(student2);
    }

    @Test
    @DisplayName("Secure Upload validates magic bytes, isolates ownership, extracts TXT text, and deletes securely")
    void testDocumentUploadSecurityAndOwnership() {
        MockMultipartFile spoofedExe = new MockMultipartFile(
                "file", "fake.png", "image/png", "MZ_EXECUTABLE_PAYLOAD".getBytes(StandardCharsets.UTF_8));
        assertThrows(BadRequestException.class, () -> documentStorageService.storeAndExtract(student1.getId(), spoofedExe));

        MockMultipartFile scriptTxt = new MockMultipartFile(
                "file", "xss.txt", "text/plain", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        assertThrows(BadRequestException.class, () -> documentStorageService.storeAndExtract(student1.getId(), scriptTxt));

        MockMultipartFile validTxt = new MockMultipartFile(
                "file", "notice.txt", "text/plain",
                "Join SEBI approved VIP group for 100% guaranteed daily profit via UPI.".getBytes(StandardCharsets.UTF_8));
        UploadedDocument saved = documentStorageService.storeAndExtract(student1.getId(), validTxt);
        assertNotNull(saved.getId());
        assertEquals("DIRECT_TXT", saved.getOcrMethod());
        assertTrue(saved.getExtractedText().contains("100% guaranteed"));

        // Student 2 cannot read or delete Student 1's document
        assertThrows(ResourceNotFoundException.class, () -> documentStorageService.downloadOwnedDocument(student2.getId(), saved.getId()));
        assertThrows(ResourceNotFoundException.class, () -> documentStorageService.deleteOwnedDocument(student2.getId(), saved.getId()));

        documentStorageService.deleteOwnedDocument(student1.getId(), saved.getId());
        assertThrows(ResourceNotFoundException.class, () -> documentStorageService.getOwnedDocument(student1.getId(), saved.getId()));
    }

    @Test
    @DisplayName("Module A: Scam Detector, Misinformation Check + Flagging, Finfluencer & Risk Analyzer")
    void testInvestorProtectionModules() {
        ScamAnalysisResponse scam = protectionService.analyzeScam(
                student1.getId(),
                "SEBI approved Telegram VIP group! 100% guaranteed profit, send ₹5000 processing fee to personal UPI immediately.",
                null,
                null
        );
        assertTrue(scam.riskScore() >= 50);
        assertTrue(Set.of("HIGH", "CRITICAL").contains(scam.riskCategory()));
        assertFalse(scam.evidenceItems().isEmpty());
        assertTrue(scam.disclaimer().toLowerCase().contains("does not prove fraud") || scam.disclaimer().toLowerCase().contains("do not prove fraud"));
        assertFalse(notificationService.getNotifications(student1.getId()).isEmpty());

        MisinformationResponse falseClaim = protectionService.checkMisinformation(
                student1.getId(),
                "SEBI approved WhatsApp group guarantees doubling equity returns in 15 days."
        );
        assertEquals("FALSE", falseClaim.verdict());
        assertFalse(falseClaim.sourceCitations().isEmpty());

        MisinformationResponse flagged = protectionService.flagMisinformation(student1.getId(), falseClaim.id(), "Testing dispute workflow");
        assertTrue(flagged.userFlaggedIncorrect());
        assertFalse(userReportService.getMyReports(student1.getId()).isEmpty());

        MisinformationResponse unverified = protectionService.checkMisinformation(
                student1.getId(),
                "Private boutique XYZ expects obscure commodity price swing next quarter."
        );
        assertEquals("UNVERIFIED", unverified.verdict());
        assertTrue(unverified.insufficientInformation());

        FinfluencerResponse finf = protectionService.analyzeFinfluencer(
                student1.getId(),
                new FinfluencerRequest("https://social.example/post/1", "@trader_xyz",
                        "Sure shot 100% accuracy options call! Use code VIP20 and join my paid Telegram channel now.")
        );
        assertEquals("HIGH_RISK", finf.credibilityRating());
        assertFalse(finf.promotionalIndicators().isEmpty());
        assertTrue(finf.registrationNote().contains("SEBI"));

        InvestmentRiskResponse risk = protectionService.analyzeInvestmentRisk(student1.getId(), "NIFTYBEES");
        assertEquals("NIFTYBEES", risk.symbol());
        assertTrue(risk.sampleData());
        assertTrue(risk.riskScore() >= 15);
        assertFalse(risk.historicalSeries().isEmpty());
    }

    @Test
    @DisplayName("Module B: Multilingual Learning Assistant, Learning Hub Certificates, Quizzes & Awareness Centre")
    void testEducationModules() {
        AssistantMessageDto en = educationService.askLearningAssistant(
                student1.getId(), new AssistantChatRequest("Explain SIP in mutual funds", "BEGINNER", "en"));
        assertTrue(en.content().toLowerCase().contains("sip"));

        AssistantMessageDto hi = educationService.askLearningAssistant(
                student1.getId(), new AssistantChatRequest("SIP समझाएं", "BEGINNER", "hi"));
        assertTrue(hi.content().contains("SIP"));

        AssistantMessageDto mr = educationService.askLearningAssistant(
                student1.getId(), new AssistantChatRequest("SIP म्हणजे काय?", "BEGINNER", "mr"));
        assertTrue(mr.content().contains("SIP"));
        assertEquals(6, educationService.getAssistantHistory(student1.getId()).size());

        List<LearningModuleDto> modules = educationService.getLearningModules(student1.getId());
        assertFalse(modules.isEmpty());
        LearningModuleDto completed = educationService.updateModuleProgress(student1.getId(), modules.get(0).id(), 100, true);
        assertEquals("COMPLETED", completed.userStatus());
        assertNotNull(completed.certificateCode());

        byte[] certPdf = educationService.exportModuleCertificatePdf(student1.getId(), modules.get(0).id());
        assertTrue(certPdf.length > 500);
        assertEquals("%PDF", new String(certPdf, 0, 4, StandardCharsets.US_ASCII));

        List<QuizSummaryDto> assessments = educationService.getQuizzes(true);
        assertFalse(assessments.isEmpty());
        QuizSummaryDto firstAssessment = assessments.get(0);
        QuizResultDto quizResult = educationService.submitQuizAttempt(
                student1.getId(), firstAssessment.id(), Map.of(), true, 95);
        assertEquals(0, quizResult.scorePct());
        assertFalse(quizResult.weakTopics().isEmpty());
        assertFalse(quizResult.recommendedModules().isEmpty());

        assertFalse(educationService.getAwarenessResources("ALL", "en").isEmpty());
    }

    @Test
    @DisplayName("Module C: Virtual Trading Simulator, Financial Health Score, Goal Planner & AI Report PDF")
    void testTradingAndIntelligenceModules() {
        PortfolioResponse init = tradingService.getPortfolio(student1.getId());
        assertEquals(0, init.cashBalance().compareTo(new BigDecimal("100000.00")));

        PortfolioResponse afterBuy = tradingService.placeOrder(student1.getId(), new OrderRequest("NIFTYBEES", "BUY", 10));
        assertTrue(afterBuy.cashBalance().compareTo(new BigDecimal("100000.00")) < 0);
        assertEquals(1, afterBuy.holdings().size());

        assertThrows(BadRequestException.class, () ->
                tradingService.placeOrder(student1.getId(), new OrderRequest("TCS", "BUY", 10000)));

        PortfolioResponse afterSell = tradingService.placeOrder(student1.getId(), new OrderRequest("NIFTYBEES", "SELL", 10));
        assertTrue(afterSell.holdings().isEmpty());
        assertEquals(2, afterSell.transactions().size());

        tradingService.addToWatchlist(student1.getId(), "RELIANCE");
        assertEquals(1, tradingService.getPortfolio(student1.getId()).watchlist().size());
        assertFalse(tradingService.getLeaderboard(student1.getId()).isEmpty());

        PortfolioResponse reset = tradingService.resetPortfolio(student1.getId());
        assertEquals(0, reset.cashBalance().compareTo(new BigDecimal("100000.00")));
        assertEquals(1, reset.resetCount());

        // Goal Planner + Health Score + AI Report PDF
        SavingsGoal goal = new SavingsGoal();
        goal.setUser(student1);
        goal.setName("Emergency Buffer");
        goal.setTargetAmount(new BigDecimal("12000.00"));
        goal.setCurrentAmount(new BigDecimal("3000.00"));
        goal.setTargetDate(LocalDate.now().plusDays(90));
        savingsGoalRepository.save(goal);

        SmartGoalPlanResponse goalPlan = intelligenceService.getSmartGoalPlan(student1.getId());
        assertEquals(1, goalPlan.activeGoalCount());
        assertTrue(goalPlan.totalMonthlyRequired().compareTo(BigDecimal.ZERO) > 0);

        SmartHealthScoreResponse health = intelligenceService.getOrCalculateHealthScore(student1.getId(), true);
        assertTrue(health.overallScore() >= 0 && health.overallScore() <= 100);
        assertEquals(5, health.categories().size());

        AiFinancialReportDto report = intelligenceService.generateAiReport(student1.getId(), "MONTHLY");
        assertNotNull(report.id());
        byte[] reportPdf = intelligenceService.downloadGeneratedReportPdf(student1.getId(), report.id());
        assertEquals("%PDF", new String(reportPdf, 0, 4, StandardCharsets.US_ASCII));
    }

    @Test
    @DisplayName("Module D Security: Non-admin users receive 403 Forbidden on Admin v2 endpoints; Admins succeed")
    @WithMockUser(username = "student@finova.edu", roles = {"STUDENT"})
    void testAdminEndpointsBlockedForStudents() throws Exception {
        mockMvc.perform(get("/api/admin/v2/analytics"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/v2/reports"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Module D Security: Admin users can access Admin v2 analytics & reports")
    @WithMockUser(username = "admin@finova.edu", roles = {"ADMIN"})
    void testAdminEndpointsAllowedForAdmins() throws Exception {
        mockMvc.perform(get("/api/admin/v2/analytics"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/v2/reports"))
                .andExpect(status().isOk());
    }
}
