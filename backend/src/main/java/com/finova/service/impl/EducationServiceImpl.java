package com.finova.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.dto.education.EducationDtos.*;
import com.finova.entity.*;
import com.finova.entity.enums.NotificationType;
import com.finova.exception.BadRequestException;
import com.finova.exception.ResourceNotFoundException;
import com.finova.repository.*;
import com.finova.service.AiGatewayService;
import com.finova.service.EducationService;
import com.finova.service.NotificationService;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.List;

@Service
public class EducationServiceImpl implements EducationService {

    private final AiChatMessageRepository chatMessageRepository;
    private final LearningModuleRepository moduleRepository;
    private final LearningProgressRepository progressRepository;
    private final QuizRepository quizRepository;
    private final QuizAttemptRepository attemptRepository;
    private final RegulatoryResourceRepository resourceRepository;
    private final UserPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;
    private final AiGatewayService aiGatewayService;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public EducationServiceImpl(
            AiChatMessageRepository chatMessageRepository,
            LearningModuleRepository moduleRepository,
            LearningProgressRepository progressRepository,
            QuizRepository quizRepository,
            QuizAttemptRepository attemptRepository,
            RegulatoryResourceRepository resourceRepository,
            UserPreferenceRepository preferenceRepository,
            UserRepository userRepository,
            AiGatewayService aiGatewayService,
            NotificationService notificationService) {
        this.chatMessageRepository = chatMessageRepository;
        this.moduleRepository = moduleRepository;
        this.progressRepository = progressRepository;
        this.quizRepository = quizRepository;
        this.attemptRepository = attemptRepository;
        this.resourceRepository = resourceRepository;
        this.preferenceRepository = preferenceRepository;
        this.userRepository = userRepository;
        this.aiGatewayService = aiGatewayService;
        this.notificationService = notificationService;
    }

    // -------------------------------------------------------------------------
    // Feature 5: AI Financial Learning Assistant
    // -------------------------------------------------------------------------

    @Override
    @Transactional
    public AssistantMessageDto askLearningAssistant(Long userId, AssistantChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new BadRequestException("Enter a financial topic or question to ask the Learning Assistant.");
        }
        User user = getUser(userId);
        String level = normalizeDifficulty(request.difficultyLevel(), userId);
        String lang = normalizeLang(request.language(), userId);
        String question = request.message().trim();

        AiChatMessage userMsg = new AiChatMessage();
        userMsg.setUser(user);
        userMsg.setSessionType("LEARNING");
        userMsg.setDifficultyLevel(level);
        userMsg.setLanguage(lang);
        userMsg.setRole("USER");
        userMsg.setContent(question);
        chatMessageRepository.save(userMsg);

        String langName = switch (lang) {
            case "hi" -> "Hindi (हिन्दी, Devanagari script with simple financial terms)";
            case "mr" -> "Marathi (मराठी, Devanagari script with simple financial terms)";
            default -> "English";
        };

        String systemPrompt = String.format("""
                You are FINOVA's AI Financial Learning Tutor aligned with NISM/SEBI investor education principles.
                Target Learner Mode: %s
                Response Language: %s
                Topics covered: Stock markets, mutual funds, SIPs, ETFs, bonds, risk & diversification, personal finance, and SEBI investor rights.
                Guidelines:
                - Use simple, structured explanations appropriate to %s level.
                - Always include one concrete numerical/Indian Rupee (₹) example.
                - End with 1 brief educational takeaway.
                - NEVER recommend buying/selling specific stocks or promise guaranteed returns.
                """, level, langName, level);

        Optional<String> aiReply = aiGatewayService.generateText(userId, "LEARNING_ASSISTANT", systemPrompt, question);
        String modelUsed = aiReply.isPresent() ? "Gemini Tutor" : "FINOVA Curriculum Engine";
        String answer = aiReply.orElseGet(() -> buildMultilingualTutorFallback(question, level, lang));
        List<String> followUps = buildFollowUps(lang);

        AiChatMessage assistantMsg = new AiChatMessage();
        assistantMsg.setUser(user);
        assistantMsg.setSessionType("LEARNING");
        assistantMsg.setDifficultyLevel(level);
        assistantMsg.setLanguage(lang);
        assistantMsg.setRole("ASSISTANT");
        assistantMsg.setContent(answer);
        assistantMsg.setFollowUpJson(writeJson(followUps));
        assistantMsg.setModelUsed(modelUsed);
        AiChatMessage saved = chatMessageRepository.save(assistantMsg);

        aiGatewayService.recordAudit(userId, "LEARNING_ASSISTANT", aiReply.isPresent() ? "GEMINI_AI" : "HYBRID_RULES",
                Math.max(20, (question.length() + answer.length()) / 4), 85, false, "SUCCESS",
                level + "/" + lang + " tutor reply");

        return toAssistantDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssistantMessageDto> getAssistantHistory(Long userId) {
        return chatMessageRepository.findByUserIdAndSessionTypeOrderByCreatedAtAsc(userId, "LEARNING").stream()
                .map(this::toAssistantDto)
                .toList();
    }

    @Override
    @Transactional
    public void clearAssistantHistory(Long userId) {
        chatMessageRepository.deleteByUserIdAndSessionType(userId, "LEARNING");
    }

    // -------------------------------------------------------------------------
    // Feature 6: Interactive Learning Hub
    // -------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public List<LearningModuleDto> getLearningModules(Long userId) {
        List<LearningModule> modules = moduleRepository.findByIsPublishedTrueOrderByDisplayOrderAsc();
        Map<Long, LearningProgress> progressMap = new HashMap<>();
        for (LearningProgress lp : progressRepository.findByUserIdOrderByUpdatedAtDesc(userId)) {
            progressMap.put(lp.getModule().getId(), lp);
        }
        Map<Long, Long> moduleQuizMap = new HashMap<>();
        for (Quiz q : quizRepository.findByIsPublishedTrueOrderByIdAsc()) {
            if (q.getModule() != null) {
                moduleQuizMap.putIfAbsent(q.getModule().getId(), q.getId());
            }
        }
        return modules.stream()
                .map(m -> toModuleDto(m, progressMap.get(m.getId()), moduleQuizMap.get(m.getId())))
                .toList();
    }

    @Override
    @Transactional
    public LearningModuleDto updateModuleProgress(Long userId, Long moduleId, int progressPct, boolean completed) {
        User user = getUser(userId);
        LearningModule module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Learning module not found."));

        LearningProgress lp = progressRepository.findByUserIdAndModuleId(userId, moduleId)
                .orElseGet(() -> {
                    LearningProgress created = new LearningProgress();
                    created.setUser(user);
                    created.setModule(module);
                    return created;
                });

        int clampedPct = Math.max(0, Math.min(100, completed ? 100 : progressPct));
        lp.setProgressPct(clampedPct);
        boolean isDone = completed || clampedPct >= 100;
        lp.setStatus(isDone ? "COMPLETED" : (clampedPct > 0 ? "IN_PROGRESS" : "NOT_STARTED"));

        if (isDone) {
            if (lp.getCompletedAt() == null) lp.setCompletedAt(Instant.now());
            if (lp.getCertificateCode() == null || lp.getCertificateCode().isBlank()) {
                lp.setCertificateCode(generateCertCode(userId, moduleId));
            }
            notificationService.createNotification(
                    userId,
                    "Lesson Completed: " + module.getTitle(),
                    "You completed '" + module.getTitle() + "'. Your completion certificate (" + lp.getCertificateCode() + ") is ready to download.",
                    NotificationType.LEARNING_REMINDER,
                    "/learning-hub"
            );
        }

        LearningProgress saved = progressRepository.save(lp);
        Long quizId = quizRepository.findByModuleIdAndIsPublishedTrue(moduleId).stream()
                .findFirst().map(Quiz::getId).orElse(null);
        return toModuleDto(module, saved, quizId);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportModuleCertificatePdf(Long userId, Long moduleId) {
        User user = getUser(userId);
        LearningModule module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Learning module not found."));
        LearningProgress lp = progressRepository.findByUserIdAndModuleId(userId, moduleId)
                .filter(p -> "COMPLETED".equalsIgnoreCase(p.getStatus()))
                .orElseThrow(() -> new BadRequestException("Complete this learning module before downloading its certificate."));

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 48, 48, 48, 48);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font brand = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 24, new Color(123, 100, 235));
            Font heading = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 28, new Color(41, 39, 53));
            Font nameFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 22, new Color(101, 169, 130));
            Font body = FontFactory.getFont(FontFactory.HELVETICA, 13, new Color(80, 78, 96));
            Font meta = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(133, 131, 146));

            Paragraph pBrand = new Paragraph("FINOVA 2.0 • INVESTOR LITERACY ACADEMY", brand);
            pBrand.setAlignment(Element.ALIGN_CENTER);
            pBrand.setSpacingAfter(18);
            doc.add(pBrand);

            Paragraph pTitle = new Paragraph("Certificate of Financial Literacy Completion", heading);
            pTitle.setAlignment(Element.ALIGN_CENTER);
            pTitle.setSpacingAfter(24);
            doc.add(pTitle);

            Paragraph pSub = new Paragraph("This educational certificate is proudly presented to", body);
            pSub.setAlignment(Element.ALIGN_CENTER);
            pSub.setSpacingAfter(10);
            doc.add(pSub);

            Paragraph pUser = new Paragraph(user.getFullName(), nameFont);
            pUser.setAlignment(Element.ALIGN_CENTER);
            pUser.setSpacingAfter(16);
            doc.add(pUser);

            Paragraph pModule = new Paragraph("for successfully completing the module:\n\"" + module.getTitle() + "\" (" + module.getDifficulty() + ")", body);
            pModule.setAlignment(Element.ALIGN_CENTER);
            pModule.setSpacingAfter(28);
            doc.add(pModule);

            Paragraph pCode = new Paragraph(
                    "Certificate ID: " + lp.getCertificateCode()
                            + "   |   Completed On: " + LocalDate.now()
                            + "\nVerified Educational Source Referenced: " + (module.getReadingSourceName() != null ? module.getReadingSourceName() : "FINOVA Curriculum"),
                    meta
            );
            pCode.setAlignment(Element.ALIGN_CENTER);
            doc.add(pCode);

            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new BadRequestException("Unable to generate completion certificate PDF.");
        }
    }

    // -------------------------------------------------------------------------
    // Features 6 & 11: Quizzes & Investment Knowledge Assessment
    // -------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public List<QuizSummaryDto> getQuizzes(boolean assessmentsOnly) {
        List<Quiz> list = assessmentsOnly
                ? quizRepository.findByIsAssessmentTrueAndIsPublishedTrueOrderByIdAsc()
                : quizRepository.findByIsPublishedTrueOrderByIdAsc();
        return list.stream().map(this::toQuizSummary).toList();
    }

    @Override
    @Transactional
    public QuizResultDto submitQuizAttempt(Long userId, Long quizId, Map<String, Integer> selections,
                                           boolean timedMode, int durationSeconds) {
        User user = getUser(userId);
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz or assessment not found."));

        List<QuizQuestionDto> questions = readQuestions(quiz.getQuestionsJson());
        if (questions.isEmpty()) {
            throw new BadRequestException("This quiz currently has no published questions.");
        }

        Map<String, Integer> safeSelections = selections != null ? selections : Map.of();
        int correctCount = 0;
        Set<String> weakTopics = new LinkedHashSet<>();
        List<QuestionFeedbackDto> feedback = new ArrayList<>();

        for (QuizQuestionDto q : questions) {
            int chosen = safeSelections.getOrDefault(q.id(), -1);
            boolean isRight = chosen == q.correctIndex();
            if (isRight) {
                correctCount++;
            } else if (q.topic() != null && !q.topic().isBlank()) {
                weakTopics.add(q.topic());
            }
            feedback.add(new QuestionFeedbackDto(
                    q.id(), q.topic(), isRight, chosen, q.correctIndex(), q.explanation()
            ));
        }

        int scorePct = (int) Math.round((correctCount * 100.0) / questions.size());

        QuizAttempt attempt = new QuizAttempt();
        attempt.setUser(user);
        attempt.setQuiz(quiz);
        attempt.setScorePct(scorePct);
        attempt.setCorrectCount(correctCount);
        attempt.setTotalQuestions(questions.size());
        attempt.setTimedMode(timedMode);
        attempt.setDurationSeconds(Math.max(0, durationSeconds));
        attempt.setWeakTopicsJson(writeJson(new ArrayList<>(weakTopics)));
        attempt.setAnswersJson(writeJson(safeSelections));
        QuizAttempt savedAttempt = attemptRepository.save(attempt);

        if (quiz.getModule() != null && scorePct >= 60) {
            LearningProgress lp = progressRepository.findByUserIdAndModuleId(userId, quiz.getModule().getId())
                    .orElseGet(() -> {
                        LearningProgress created = new LearningProgress();
                        created.setUser(user);
                        created.setModule(quiz.getModule());
                        return created;
                    });
            lp.setQuizPassed(true);
            lp.setProgressPct(100);
            lp.setStatus("COMPLETED");
            if (lp.getCompletedAt() == null) lp.setCompletedAt(Instant.now());
            if (lp.getCertificateCode() == null) lp.setCertificateCode(generateCertCode(userId, quiz.getModule().getId()));
            progressRepository.save(lp);
        }

        List<LearningModuleDto> recommended = recommendModulesForWeakTopics(userId, weakTopics);

        return new QuizResultDto(
                savedAttempt.getId(),
                quiz.getId(),
                quiz.getTitle(),
                scorePct,
                correctCount,
                questions.size(),
                timedMode,
                Math.max(0, durationSeconds),
                new ArrayList<>(weakTopics),
                recommended,
                feedback,
                savedAttempt.getCreatedAt()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<QuizAttemptHistoryDto> getAttemptHistory(Long userId) {
        return attemptRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(a -> new QuizAttemptHistoryDto(
                        a.getId(),
                        a.getQuiz().getId(),
                        a.getQuiz().getTitle(),
                        a.getQuiz().getTopic(),
                        a.getQuiz().getDifficulty(),
                        a.getScorePct(),
                        a.getCorrectCount(),
                        a.getTotalQuestions(),
                        Boolean.TRUE.equals(a.getTimedMode()),
                        a.getDurationSeconds(),
                        readStringList(a.getWeakTopicsJson()),
                        a.getCreatedAt()
                ))
                .toList();
    }

    // -------------------------------------------------------------------------
    // Feature 8: SEBI Investor Awareness Centre
    // -------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public List<RegulatoryResourceDto> getAwarenessResources(String category, String language) {
        List<RegulatoryResource> list = (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category))
                ? resourceRepository.findByCategoryAndIsActiveTrueOrderByDisplayOrderAsc(category.trim().toUpperCase(Locale.ROOT))
                : resourceRepository.findByIsActiveTrueOrderByDisplayOrderAsc();
        String langFilter = language != null && !language.isBlank() ? language.trim().toLowerCase(Locale.ROOT) : "";
        return list.stream()
                .filter(r -> langFilter.isEmpty() || r.getLanguage().equalsIgnoreCase(langFilter) || "en".equalsIgnoreCase(r.getLanguage()))
                .map(r -> new RegulatoryResourceDto(
                        r.getId(), r.getCategory(), r.getTitle(), r.getSummary(),
                        r.getOfficialSource(), r.getOfficialUrl(), r.getLanguage(), r.getDisplayOrder()
                ))
                .toList();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private List<LearningModuleDto> recommendModulesForWeakTopics(Long userId, Set<String> weakTopics) {
        if (weakTopics.isEmpty()) return List.of();
        List<LearningModuleDto> all = getLearningModules(userId);
        List<LearningModuleDto> matched = new ArrayList<>();
        for (LearningModuleDto m : all) {
            for (String topic : weakTopics) {
                String t = topic.toLowerCase(Locale.ROOT);
                if (m.category().toLowerCase(Locale.ROOT).contains(t)
                        || m.title().toLowerCase(Locale.ROOT).contains(t)
                        || m.summary().toLowerCase(Locale.ROOT).contains(t)) {
                    matched.add(m);
                    break;
                }
            }
        }
        return matched.isEmpty() ? all.stream().limit(2).toList() : matched.stream().limit(4).toList();
    }

    private String buildMultilingualTutorFallback(String question, String level, String lang) {
        String q = question.toLowerCase(Locale.ROOT);
        if ("hi".equals(lang)) {
            if (q.contains("sip") || q.contains("mutual")) {
                return "📚 **SIP और म्यूचुअल फंड (" + level + " स्तर)**:\n"
                        + "SIP (Systematic Investment Plan) में आप हर महीने एक निश्चित राशि (जैसे ₹1,000) म्यूचुअल फंड में निवेश करते हैं। इससे रुपया-कॉस्ट एवरेजिंग का लाभ मिलता है।\n\n"
                        + "• **उदाहरण**: ₹2,000 प्रति माह निवेश करने पर लंबी अवधि में बाजार के उतार-चढ़ाव संतुलित हो सकते हैं, हालांकि रिटर्न बाजार जोखिम पर निर्भर करते हैं और गारंटीड नहीं होते।\n"
                        + "• **मुख्य सीख**: निवेश से पहले हमेशा SEBI-पंजीकृत प्लेटफॉर्म और रिस्कोमीटर (Riskometer) जांचें।";
            }
            return "📘 **वित्तीय साक्षरता मार्गदर्शिका (" + level + " स्तर)**:\n"
                    + "आपके प्रश्न '" + question + "' के लिए मूल सिद्धांत:\n"
                    + "1. **विविधीकरण (Diversification)**: अपना पूरा पैसा एक ही स्टॉक या संपत्ति में न लगाएं।\n"
                    + "2. **जोखिम और रिटर्न**: शेयर बाजार, ETF और म्यूचुअल फंड में रिटर्न गारंटीड नहीं होते।\n"
                    + "3. **आपातकालीन फंड**: निवेश शुरू करने से पहले 3–6 महीने के खर्च के बराबर सुरक्षित बचत रखें।\n"
                    + "• **मुख्य सीख**: किसी भी अनरजिस्टर्ड सलाह या 'पक्का मुनाफा' वाले दावे से सावधान रहें।";
        }
        if ("mr".equals(lang)) {
            if (q.contains("sip") || q.contains("mutual")) {
                return "📚 **SIP आणि म्युच्युअल फंड (" + level + " स्तर)**:\n"
                        + "SIP (Systematic Investment Plan) म्हणजे दरमहा ठराविक रक्कम (उदा. ₹1,000) म्युच्युअल फंडमध्ये गुंतवणे. यामुळे बाजारातील चढ-उतारांचा सरासरी खर्च कमी होण्यास मदत होते.\n\n"
                        + "• **उदाहरण**: दरमहा ₹2,000 गुंतवणूक केल्यास दीर्घकाळात शिस्तबद्ध बचत होते, पण परतावा बाजाराच्या जोखमीवर अवलंबून असतो आणि हमी नसते.\n"
                        + "• **महत्त्वाचा धडा**: गुंतवणुकीपूर्वी नेहमी SEBI-नोंदणीकृत मध्यस्थ आणि Riskometer तपासा.";
            }
            return "📘 **आर्थिक साक्षरता मार्गदर्शन (" + level + " स्तर)**:\n"
                    + "तुमच्या प्रश्नासाठी ('" + question + "') महत्त्वाचे मुद्दे:\n"
                    + "1. **विविधीकरण (Diversification)**: सर्व पैसे एकाच शेअरमध्ये न गुंतवता ETF, म्युच्युअल फंड आणि सुरक्षित बचत यांत विभागा.\n"
                    + "2. **जोखीम समजून घ्या**: शेअर बाजारातील परतावा कधीही निश्चित किंवा गारंटीड नसतो.\n"
                    + "3. **आपत्कालीन निधी**: गुंतवणुकीपूर्वी 3–6 महिन्यांच्या खर्चाइतकी सुरक्षित रक्कम बाजूला ठेवा.";
        }
        if (q.contains("sip") || q.contains("mutual")) {
            return String.format("**Understanding SIPs & Mutual Funds (%s Level)**\n\n"
                    + "A **Systematic Investment Plan (SIP)** lets you invest a fixed amount periodically (for example, ₹1,500 every month) into a mutual fund instead of timing the market.\n\n"
                    + "• **Example**: Investing ₹1,500/month buys more units when market NAV dips and fewer units when NAV rises (rupee-cost averaging).\n"
                    + "• **Risk Reminder**: Mutual fund returns are market-linked and never guaranteed. Always inspect the SEBI Riskometer, expense ratio, and investment horizon.", level);
        }
        if (q.contains("etf") || q.contains("bond") || q.contains("stock")) {
            return String.format("**Market Instruments & Diversification (%s Level)**\n\n"
                    + "• **Stocks** represent fractional ownership in one company (higher single-company concentration risk).\n"
                    + "• **ETFs** trade on exchanges like NSE/BSE and hold a basket (e.g., NIFTYBEES tracks 50 large Indian companies).\n"
                    + "• **Bonds** are debt instruments paying coupon interest with lower volatility than equities, though credit & interest-rate risks apply.\n\n"
                    + "• **Example**: Splitting ₹10,000 across broad index ETFs and high-grade debt instruments reduces reliance on any single company's performance.", level);
        }
        return String.format("**FINOVA Financial Education (%s Level)**\n\n"
                + "Key principles for '%s':\n"
                + "1. **Emergency Buffer First**: Maintain 3–6 months of core expenses before taking market risk.\n"
                + "2. **Diversification**: Avoid putting all ₹ savings into a single stock or tip.\n"
                + "3. **Investor Rights**: Under SEBI rules, no registered advisor may promise guaranteed stock returns. Always check https://investor.sebi.gov.in.", level, question);
    }

    private List<String> buildFollowUps(String lang) {
        if ("hi".equals(lang)) {
            return List.of(
                    "SIP और एकमुश्त निवेश में क्या अंतर है?",
                    "ETF और म्यूचुअल फंड कैसे अलग हैं?",
                    "SEBI SCORES पर शिकायत कैसे करें?"
            );
        }
        if ("mr".equals(lang)) {
            return List.of(
                    "SIP आणि एकरकमी गुंतवणूक यात काय फरक आहे?",
                    "ETF आणि म्युच्युअल फंड यामधील फरक काय?",
                    "SEBI नोंदणी कशी तपासावी?"
            );
        }
        return List.of(
                "How does an index ETF differ from an equity mutual fund?",
                "Explain rupee-cost averaging in a ₹2,000 SIP with an example",
                "What are my investor rights if a broker freezes my account?",
                "How do bonds reduce portfolio volatility?"
        );
    }

    private String normalizeDifficulty(String raw, Long userId) {
        if (raw != null && !raw.isBlank()) {
            String u = raw.trim().toUpperCase(Locale.ROOT);
            if (Set.of("BEGINNER", "INTERMEDIATE", "ADVANCED").contains(u)) return u;
        }
        return preferenceRepository.findByUserId(userId)
                .map(UserPreference::getAiLearningLevel)
                .orElse("BEGINNER");
    }

    private String normalizeLang(String raw, Long userId) {
        if (raw != null && !raw.isBlank()) {
            String l = raw.trim().toLowerCase(Locale.ROOT);
            if (Set.of("en", "hi", "mr").contains(l)) return l;
        }
        return preferenceRepository.findByUserId(userId)
                .map(UserPreference::getLanguage)
                .orElse("en");
    }

    private String generateCertCode(Long userId, Long moduleId) {
        return "FINOVA-" + userId + "-" + moduleId + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private AssistantMessageDto toAssistantDto(AiChatMessage m) {
        return new AssistantMessageDto(
                m.getId(), m.getRole(), m.getContent(), m.getDifficultyLevel(), m.getLanguage(),
                readStringList(m.getFollowUpJson()), m.getModelUsed(), m.getCreatedAt()
        );
    }

    private LearningModuleDto toModuleDto(LearningModule m, LearningProgress p, Long quizId) {
        return new LearningModuleDto(
                m.getId(), m.getSlug(), m.getCategory(), m.getDifficulty(),
                m.getTitle(), m.getTitleHi(), m.getTitleMr(), m.getSummary(),
                m.getContentEn(), m.getContentHi(), m.getContentMr(),
                m.getVideoUrl(), m.getReadingSourceName(), m.getReadingSourceUrl(),
                m.getDurationMinutes(), m.getDisplayOrder(),
                p != null ? p.getStatus() : "NOT_STARTED",
                p != null ? p.getProgressPct() : 0,
                p != null && Boolean.TRUE.equals(p.getQuizPassed()),
                p != null ? p.getCertificateCode() : null,
                quizId
        );
    }

    private QuizSummaryDto toQuizSummary(Quiz q) {
        List<QuizQuestionPublicDto> publicQs = readQuestions(q.getQuestionsJson()).stream()
                .map(item -> new QuizQuestionPublicDto(item.id(), item.topic(), item.prompt(), item.options()))
                .toList();
        return new QuizSummaryDto(
                q.getId(),
                q.getModule() != null ? q.getModule().getId() : null,
                q.getTitle(), q.getTopic(), q.getDifficulty(),
                Boolean.TRUE.equals(q.getIsAssessment()),
                q.getTimeLimitSeconds(),
                publicQs
        );
    }

    private List<QuizQuestionDto> readQuestions(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private List<String> readStringList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }
}
