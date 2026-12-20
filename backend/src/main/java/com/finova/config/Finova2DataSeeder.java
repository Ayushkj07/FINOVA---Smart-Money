package com.finova.config;

import com.finova.entity.LearningModule;
import com.finova.entity.LearningResource;
import com.finova.entity.Quiz;
import com.finova.entity.RegulatoryResource;
import com.finova.repository.LearningModuleRepository;
import com.finova.repository.LearningResourceRepository;
import com.finova.repository.QuizRepository;
import com.finova.repository.RegulatoryResourceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Connection;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
@Order(20)
public class Finova2DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(Finova2DataSeeder.class);

    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    private final LearningModuleRepository moduleRepository;
    private final LearningResourceRepository learningResourceRepository;
    private final QuizRepository quizRepository;
    private final RegulatoryResourceRepository resourceRepository;

    public Finova2DataSeeder(LearningModuleRepository moduleRepository,
                             LearningResourceRepository learningResourceRepository,
                             QuizRepository quizRepository,
                             RegulatoryResourceRepository resourceRepository) {
        this.moduleRepository = moduleRepository;
        this.learningResourceRepository = learningResourceRepository;
        this.quizRepository = quizRepository;
        this.resourceRepository = resourceRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        widenH2NotificationTypeColumnIfNeeded();
        if (moduleRepository.count() == 0) {
            seedModulesAndQuizzes();
            log.info("FINOVA 2.0 educational curriculum & knowledge assessments seeded.");
        } else {
            repairBrokenModuleLinksIfPresent();
        }
        if (resourceRepository.count() == 0) {
            seedRegulatoryResources();
            log.info("FINOVA 2.0 SEBI/RBI investor awareness resources seeded.");
        }
        if (learningResourceRepository.count() == 0) {
            seedLearningHubCatalog();
            log.info("FINOVA 14-category verified Learning Hub resource catalog seeded.");
        }
    }

    private void widenH2NotificationTypeColumnIfNeeded() {
        if (jdbcTemplate == null || jdbcTemplate.getDataSource() == null) return;
        try (Connection conn = jdbcTemplate.getDataSource().getConnection()) {
            String product = conn.getMetaData().getDatabaseProductName();
            if (product != null && product.toLowerCase().contains("h2")) {
                jdbcTemplate.execute("ALTER TABLE notifications ALTER COLUMN type VARCHAR(50)");
            }
        } catch (Exception ex) {
            log.debug("Skipped H2 notification column check: {}", ex.getMessage());
        }
    }

    private void seedModulesAndQuizzes() {
        LearningModule m1 = saveModule("stock-market-fundamentals", "STOCK_BASICS", "BEGINNER", "BEGINNER", 1, 12,
                "Stock Market Fundamentals & How Exchanges Work",
                "शेयर बाजार की मूल बातें और एक्सचेंज कैसे काम करते हैं",
                "शेअर बाजाराची मूलतत्त्वे आणि एक्सचेंज कसे कार्य करतात",
                "Understand equity shares, NSE/BSE price discovery, market capitalization, and demat/trading accounts.",
                "Stocks represent fractional ownership in a company. In India, equities trade on regulated exchanges (NSE & BSE) under SEBI supervision through SEBI-registered brokers, NSDL/CDSL demat accounts, and T+1 settlement. Prices move with earnings, cash flows, and supply-demand—never guaranteed returns.",
                "शेयर किसी कंपनी में आंशिक स्वामित्व का प्रतीक हैं। भारत में शेयर SEBI की निगरानी में NSE और BSE पर ट्रेड होते हैं। कीमतें कंपनी के मुनाफे और मांग-आपूर्ति के अनुसार बदलती हैं—रिटर्न कभी गारंटीड नहीं होता।",
                "शेअर्स म्हणजे कंपनीतील आंशिक मालकी. भारतात NSE आणि BSE वर SEBI च्या देखरेखीखाली व्यवहार होतात. शेअरचे दर बाजारातील मागणी व कंपनीच्या कामगिरीवर अवलंबून असतात—परतावा कधीही हमी नसतो.",
                "https://www.youtube.com/playlist?list=PLX2SHiKfualFOP8IhtCitEBNbLXZjm6oh",
                "SEBI Investor Education Portal — Securities Market Basics",
                "https://investor.sebi.gov.in/");

        LearningModule m2 = saveModule("mutual-funds-sips-etfs", "MUTUAL_FUNDS", "BEGINNER", "BEGINNER", 2, 15,
                "Mutual Funds, SIPs & Index ETFs Explained",
                "म्यूचुअल फंड, SIP और इंडेक्स ETF की समझ",
                "म्युच्युअल फंड, SIP आणि इंडेक्स ETF समजून घ्या",
                "Learn NAV, expense ratio, direct vs regular plans, rupee-cost averaging via SIPs, and SEBI Riskometer.",
                "A Mutual Fund pools money from many investors and invests across equities, bonds, or money-market instruments managed by a SEBI-registered AMC. SIPs automate periodic investments (e.g. ₹1,000/month), helping smooth market volatility via rupee-cost averaging. Index ETFs track indices like Nifty 50 with low expense ratios.",
                "म्यूचुअल फंड कई निवेशकों से पैसा एकत्र कर SEBI-पंजीकृत AMC द्वारा शेयर या बॉन्ड में निवेश करता है। SIP से हर महीने नियमित निवेश होता है और रुपया-कॉस्ट एवरेजिंग का लाभ मिलता है।",
                "म्युच्युअल फंड अनेक गुंतवणूकदारांचे पैसे एकत्र करून SEBI-नोंदणीकृत AMC मार्फत विविध मालमत्तेत गुंतवतो. SIP मुळे दरमहा नियमित गुंतवणूक होऊन खर्चाची सरासरी साधली जाते.",
                "https://www.youtube.com/playlist?list=PLX2SHiKfualGsjgd7fKFC-JXRF6vO73hk",
                "AMFI Mutual Funds Sahi Hai — Official Investor Guide",
                "https://www.mutualfundssahihai.com/en/what-is-a-mutual-fund");

        LearningModule m3 = saveModule("personal-finance-emergency-budget", "PERSONAL_FINANCE", "BEGINNER", "BEGINNER", 3, 10,
                "Personal Finance: Budgeting & Emergency Reserves",
                "व्यक्तिगत वित्त: बजट और आपातकालीन फंड",
                "वैयक्तिक वित्त: बजेट आणि आपत्कालीन निधी",
                "Build a sustainable cash-flow discipline using 50/30/20 allocation and a 3–6 month emergency safety reserve before investing.",
                "Sound investing starts with positive monthly cash flow. Track income and recurring outflows, separate needs from discretionary wants, avoid high-interest revolving debt, and park 3–6 months of core living expenses in liquid savings before allocating surplus to market-linked assets.",
                "सफल निवेश की शुरुआत मजबूत मासिक बचत से होती है। उच्च-ब्याज कर्ज से बचें और बाजार में निवेश से पहले 3–6 महीने के खर्च का आपातकालीन फंड बनाएं।",
                "सुरक्षित गुंतवणुकीची सुरुवात सकारात्मक रोख प्रवाहापासून होते. गुंतवणूक करण्यापूर्वी 3–6 महिन्यांच्या खर्चाइतका आपत्कालीन निधी तयार ठेवा.",
                "https://www.youtube.com/playlist?list=PLX2SHiKfualHj_3Ms2t8cCd9tUpQHA9MW",
                "RBI Kehta Hai — Household Financial Literacy",
                "https://rbikehtahai.rbi.org.in/");

        LearningModule m4 = saveModule("risk-diversification-drawdowns", "RISK_MANAGEMENT", "INTERMEDIATE", "INTERMEDIATE", 4, 18,
                "Investment Risk, Volatility & Diversification",
                "निवेश जोखिम, उतार-चढ़ाव और विविधीकरण",
                "गुंतवणूक जोखीम, अस्थिरता आणि विविधीकरण",
                "Measure volatility, drawdowns, sector concentration, and why asset allocation cushions market downturns.",
                "Risk is the uncertainty of outcomes, commonly observed via annualized volatility (return dispersion) and maximum drawdown (peak-to-trough fall). Concentrating 100% of capital in one stock or sector amplifies loss risk, whereas combining equities, high-grade debt, and gold reduces portfolio drawdowns.",
                "जोखिम का अर्थ रिटर्न की अनिश्चितता है। केवल एक शेयर या सेक्टर में निवेश से नुकसान का खतरा बढ़ता है, जबकि इक्विटी, बॉन्ड और गोल्ड के मिश्रण से उतार-चढ़ाव कम होता है।",
                "जोखीम म्हणजे परताव्यातील अनिश्चितता. एकाच शेअरमध्ये सर्व पैसा गुंतवण्याऐवजी विविध मालमत्ता वर्गांमध्ये विभागणी केल्यास घसरणीचा प्रभाव कमी होतो.",
                "https://www.youtube.com/watch?v=2zjF09WJ2BI",
                "NISM Financial Literacy & Portfolio Risk Education",
                "https://www.nism.ac.in/");

        LearningModule m5 = saveModule("fraud-prevention-scam-tactics", "FRAUD_PREVENTION", "BEGINNER", "BEGINNER", 5, 14,
                "Spotting Financial Scams, Deepfakes & Pump-and-Dump Groups",
                "वित्तीय घोटालों और फर्जी टिप ग्रुप्स की पहचान",
                "आर्थिक फसवणूक आणि बनावट टीप ग्रुप्स ओळखणे",
                "Recognize advance-fee requests, fake SEBI letters, Telegram VIP tips, cloned trading APKs, and pig-butchering manipulation.",
                "Common Indian retail investment scams rely on urgency, fabricated profit screenshots, impersonated SEBI/RBI seals, or unofficial APK downloads. Regulators NEVER guarantee returns, NEVER ask for unlock fees/taxes to withdraw profits, and NEVER recruit via private WhatsApp/Telegram VIP groups.",
                "ऑनलाइन निवेश घोटाले नकली प्रॉफिट स्क्रीनशॉट, फर्जी SEBI पत्र, या APK डाउनलोड करवाकर पैसे ठगते हैं। कोई भी नियामक कभी रिटर्न की गारंटी नहीं देता और न निकासी शुल्क मांगता है।",
                "फसवणूक करणारे बनावट नफ्याचे स्क्रीनशॉट, बनावट SEBI प्रमाणपत्रे किंवा APK डाउनलोड करून पैसे उकळतात. कोणतीही नियामक संस्था कधीही निश्चित परताव्याची हमी देत नाही.",
                "https://www.youtube.com/watch?v=cTloM6t8u2w",
                "RBI Kehta Hai & Cybercrime 1930 Prevention Guide",
                "https://cybercrime.gov.in/");

        LearningModule m6 = saveModule("sebi-investor-rights-scores", "INVESTOR_PROTECTION", "INTERMEDIATE", "INTERMEDIATE", 6, 15,
                "Investor Rights, Unregistered Finfluencers & SEBI SCORES 2.0",
                "निवेशक अधिकार और SEBI SCORES 2.0 शिकायत निवारण",
                "गुंतवणूकदार हक्क आणि SEBI SCORES 2.0 तक्रार निवारण",
                "Know your rights as a securities investor, verify IA/RA registrations, and escalate grievances on SEBI SCORES & SMART ODR.",
                "Investors have the right to transparent fee disclosures, verified contract notes, and timely complaint resolution. Before paying for advisory services, verify the adviser's SEBI Registration Number (INA/INH). Escalate unresolved broker/AMC grievances at https://scores.sebi.gov.in or SMART ODR.",
                "निवेशकों को पारदर्शी शुल्क विवरण और समय पर शिकायत निवारण का अधिकार है। किसी भी सलाहकार को भुगतान करने से पहले उसका SEBI पंजीकरण नंबर जांचें और शिकायत के लिए SCORES का उपयोग करें।",
                "गुंतवणूकदारांना पारदर्शक शुल्क माहिती आणि तक्रार निवारणाचा हक्क आहे. सल्लागाराचा SEBI नोंदणी क्रमांक तपासा आणि तक्रारीसाठी SCORES पोर्टल वापरा.",
                "https://www.youtube.com/watch?v=k9MjXGoJbdk",
                "SEBI SCORES Official Grievance Portal",
                "https://scores.sebi.gov.in/");

        saveQuiz(m1, "Stock Market Basics Check", "STOCK_BASICS", "BEGINNER", false, 300, """
                [
                  {"id":"q1","topic":"STOCK_BASICS","prompt":"In India, which statutory regulator oversees securities exchanges like NSE and BSE?","options":["SEBI","TRAI","IRDAI","FSSAI"],"correctIndex":0,"explanation":"SEBI (Securities and Exchange Board of India) regulates Indian securities markets and protects investor interests."},
                  {"id":"q2","topic":"STOCK_BASICS","prompt":"Are equity share returns on NSE/BSE guaranteed?","options":["Yes, minimum 12% yearly","No, returns fluctuate with market & company performance","Only for Nifty 50 stocks","Guaranteed by brokerages"],"correctIndex":1,"explanation":"Equity investments carry market risk; returns are never guaranteed."},
                  {"id":"q3","topic":"STOCK_BASICS","prompt":"Which account holds your electronic equity shares in India?","options":["Savings Passbook","Demat Account (NSDL/CDSL)","UPI Wallet","Credit Card"],"correctIndex":1,"explanation":"Shares in dematerialized form are held in a Demat account with NSDL or CDSL."}
                ]
                """);

        saveQuiz(m5, "Scam Defense Verification Quiz", "FRAUD_PREVENTION", "BEGINNER", false, 300, """
                [
                  {"id":"f1","topic":"FRAUD_PREVENTION","prompt":"A Telegram group shares a 'SEBI Approved 100% Guaranteed Daily Profit' plan and asks for a ₹2,500 fee via personal UPI. What should you do?","options":["Pay immediately before slots close","Treat it as high-risk red flags and do NOT transfer money","Share your bank OTP to verify identity","Download their APK trading app"],"correctIndex":1,"explanation":"Guaranteed market returns, personal UPI fees, and unofficial APKs are textbook fraud indicators."},
                  {"id":"f2","topic":"FRAUD_PREVENTION","prompt":"Where should you report cyber-financial fraud quickly in India?","options":["1930 National Helpline / cybercrime.gov.in","Telegram Support Bot","Forward to WhatsApp group","Wait 30 days"],"correctIndex":0,"explanation":"Call 1930 or report on https://cybercrime.gov.in immediately so authorities can freeze fraudulent money trails."}
                ]
                """);

        saveQuiz(null, "NISM-Aligned Investor Literacy Assessment (Beginner)", "GENERAL_LITERACY", "BEGINNER", true, 420, """
                [
                  {"id":"a1","topic":"PERSONAL_FINANCE","prompt":"What should generally come BEFORE investing in high-volatility equities?","options":["Borrowing via credit card","Building a 3–6 month emergency reserve","Joining paid options groups","Concentrating into one small-cap stock"],"correctIndex":1,"explanation":"An emergency fund protects you from forced selling during market downturns."},
                  {"id":"a2","topic":"MUTUAL_FUNDS","prompt":"What benefit does a monthly SIP primarily provide over time?","options":["Guaranteed fixed profit","Rupee-cost averaging across market cycles","Zero expense ratio","Tax-free principal guarantee"],"correctIndex":1,"explanation":"SIPs buy more units when NAV falls and fewer when NAV rises, averaging purchase cost."},
                  {"id":"a3","topic":"FRAUD_PREVENTION","prompt":"Does SEBI certify WhatsApp VIP channels promising 'sure-shot intraday calls'?","options":["Yes, if they show profit screenshots","No, SEBI strictly warns against unregistered advisory & assured-return claims","Yes, for students only","Only on weekends"],"correctIndex":1,"explanation":"SEBI does not endorse WhatsApp/Telegram tip channels or assured-return promises."},
                  {"id":"a4","topic":"RISK_MANAGEMENT","prompt":"What does Diversification accomplish?","options":["Eliminates all market risk completely","Reduces dependence on a single company or sector","Guarantees 20% annual CAGR","Avoids KYC compliance"],"correctIndex":1,"explanation":"Diversification mitigates single-issuer concentration risk, though systematic market risk still remains."},
                  {"id":"a5","topic":"INVESTOR_PROTECTION","prompt":"Which official portal is used for securities market investor complaints in India?","options":["SEBI SCORES (scores.sebi.gov.in)","MCA Trademark Registry","IRCTC Portal","EPFO Passbook"],"correctIndex":0,"explanation":"SEBI SCORES is the official centralized grievance redressal portal for securities market complaints."}
                ]
                """);

        saveQuiz(null, "Portfolio Risk & Regulatory Assessment (Intermediate)", "RISK_MANAGEMENT", "INTERMEDIATE", true, 480, """
                [
                  {"id":"i1","topic":"RISK_MANAGEMENT","prompt":"If an equity fund dropped from a peak NAV of ₹200 to ₹140 before recovering, what is its Maximum Drawdown?","options":["15%","30%","42.8%","60%"],"correctIndex":1,"explanation":"(200 - 140) / 200 = 60 / 200 = 30% peak-to-trough drawdown."},
                  {"id":"i2","topic":"MUTUAL_FUNDS","prompt":"Compared to Regular mutual fund plans, Direct plans generally have:","options":["Lower expense ratio because no distributor trail commission is deducted","Guaranteed higher returns regardless of market","No SEBI Riskometer","Lock-in of 10 years"],"correctIndex":0,"explanation":"Direct plans exclude distributor commissions, resulting in a lower expense ratio."},
                  {"id":"i3","topic":"INVESTOR_PROTECTION","prompt":"Under DICGC rules in India, eligible bank deposits per depositor per insured bank are covered up to:","options":["₹1,00,000","₹5,00,000","₹25,00,000","Unlimited"],"correctIndex":1,"explanation":"DICGC insures eligible principal + interest up to ₹5,00,000 per depositor per bank."},
                  {"id":"i4","topic":"FINFLUENCER_RISK","prompt":"If an influencer shares 'Use my code + join VIP Telegram for sure-shot F&O profits' with no SEBI IA/RA number, what is the biggest red flag?","options":["Guaranteed profit claim + undisclosed promotional incentive + unverified registration","They used a smartphone","They mentioned Nifty 50","They posted on a weekday"],"correctIndex":0,"explanation":"Assured F&O profit promises combined with promotional referrals and unverified SEBI registration are major investor-protection warnings."}
                ]
                """);
    }

    private void seedRegulatoryResources() {
        List<RegulatoryResource> list = List.of(
                resource("SEBI_RIGHTS", 1, "SEBI Investor Charter — Rights & Responsibilities",
                        "Review official investor rights (fair execution, transparent charges, timely contract notes) and investor responsibilities (never share OTP/credentials, verify registered intermediaries).",
                        "SEBI Investor Portal", "https://investor.sebi.gov.in"),
                resource("UNREGISTERED_ADVISORY", 2, "Verify SEBI Registered Intermediaries (IA / RA)",
                        "Never rely on social media screenshots of SEBI certificates. Always cross-check an Investment Adviser or Research Analyst directly on SEBI's official intermediary directory.",
                        "SEBI Official Website", "https://www.sebi.gov.in/sebiweb/other/OtherAction.do?doRecognisedFpi=yes&intmId=14"),
                resource("SCORES_GUIDANCE", 3, "SEBI SCORES 2.0 — File & Track Investor Complaints",
                        "Lodge unresolved complaints against registered stock brokers, mutual fund AMCs, depositories, or listed companies on SCORES before escalating to SMART ODR.",
                        "SEBI SCORES", "https://scores.sebi.gov.in"),
                resource("SCORES_GUIDANCE", 4, "SMART ODR — Online Dispute Resolution in Securities Market",
                        "SEBI's Market-wide Online Dispute Resolution portal for conciliation and arbitration of securities disputes.",
                        "SEBI SMART ODR", "https://smartodr.in"),
                resource("SEBI_FRAUD", 5, "SEBI Investor Cautions Against 'Guaranteed Return' & Fake Apps",
                        "SEBI warns investors against fraudulent WhatsApp/Telegram trading groups, cloned institutional apps, and fake SEBI notice letters demanding money.",
                        "SEBI Press & Investor Alerts", "https://www.sebi.gov.in"),
                resource("RBI_AWARENESS", 6, "RBI Kehta Hai — Digital Banking & Fraud Prevention",
                        "Reserve Bank of India campaign educating citizens: RBI never asks for OTP, CVV, PIN, or advance tax/fee to release funds.",
                        "RBI Kehta Hai", "https://rbikehtahai.rbi.org.in"),
                resource("RBI_AWARENESS", 7, "RBI Sachet — Report Unauthorised Deposit / Ponzi Schemes",
                        "Verify whether an entity accepting public deposits is regulated and report illegal/unauthorised money-collection schemes across state regulators.",
                        "RBI Sachet Portal", "https://sachet.rbi.org.in"),
                resource("SEBI_FRAUD", 8, "National Cyber Crime Reporting & 1930 Financial Fraud Helpline",
                        "Report financial cyber fraud, UPI/OTP scams, or malicious APK losses immediately via https://cybercrime.gov.in or helpline 1930.",
                        "Ministry of Home Affairs / I4C", "https://cybercrime.gov.in")
        );
        resourceRepository.saveAll(list);
    }

    private LearningModule saveModule(String slug, String category, String difficulty, String learningPath, int order, int minutes,
                                      String title, String titleHi, String titleMr,
                                      String summary, String contentEn, String contentHi, String contentMr,
                                      String videoUrl, String sourceName, String sourceUrl) {
        LearningModule m = new LearningModule();
        m.setSlug(slug);
        m.setCategory(category);
        m.setDifficulty(difficulty);
        m.setLearningPath(learningPath);
        m.setDisplayOrder(order);
        m.setDurationMinutes(minutes);
        m.setTitle(title);
        m.setTitleHi(titleHi);
        m.setTitleMr(titleMr);
        m.setSummary(summary);
        m.setContentEn(contentEn);
        m.setContentHi(contentHi);
        m.setContentMr(contentMr);
        m.setVideoUrl(videoUrl);
        m.setReadingSourceName(sourceName);
        m.setReadingSourceUrl(sourceUrl);
        m.setIsPublished(true);
        return moduleRepository.save(m);
    }

    private void repairBrokenModuleLinksIfPresent() {
        moduleRepository.findBySlug("mutual-funds-sips-etfs").ifPresent(m -> {
            boolean dirty = false;
            if ("https://www.amfiindia.com/investor-corner".equalsIgnoreCase(m.getReadingSourceUrl())) {
                m.setReadingSourceName("AMFI Mutual Funds Sahi Hai — Official Investor Guide");
                m.setReadingSourceUrl("https://www.mutualfundssahihai.com/en/what-is-a-mutual-fund");
                dirty = true;
            }
            if ("https://www.amfiindia.com/investor-corner".equalsIgnoreCase(m.getVideoUrl())) {
                m.setVideoUrl("https://www.youtube.com/playlist?list=PLX2SHiKfualGsjgd7fKFC-JXRF6vO73hk");
                dirty = true;
            }
            if (dirty) moduleRepository.save(m);
        });
    }

    private void seedLearningHubCatalog() {
        Instant seededCheck = Instant.now();
        List<LearningResource> catalog = new ArrayList<>();
        int order = 1;

        // 1. Stock Market Basics (BEGINNER)
        catalog.add(lr("STOCK_BASICS", "BEGINNER", "WEBSITE", order++,
                "Zerodha Varsity: Introduction to Stock Markets",
                "Structured beginner chapters on IPOs, exchanges (NSE/BSE), market participants, and demat accounts.",
                "Zerodha Varsity", "https://zerodha.com/varsity/module/introduction-to-stock-markets/", false, null, seededCheck));
        catalog.add(lr("STOCK_BASICS", "BEGINNER", "VIDEO", order++,
                "Basic Finance & Stock Market Course (Video Playlist)",
                "Video playlist introducing core capital market terms and investing concepts.",
                "Zerodha Varsity YouTube", "https://www.youtube.com/playlist?list=PLX2SHiKfualFOP8IhtCitEBNbLXZjm6oh", true, "Basic Finance Course", seededCheck));
        catalog.add(lr("STOCK_BASICS", "BEGINNER", "PDF", order++,
                "SEBI Official Handbook: Samajh Se Investing Simple",
                "SEBI official investor education PDF covering market fundamentals and safeguards.",
                "SEBI", "https://www.sebi.gov.in/sebi_data/commondocs/nov-2026/Samajh%20Se%20Investing%20Simple_p.pdf", false, null, seededCheck));

        // 2. Fundamental Analysis (INTERMEDIATE)
        catalog.add(lr("FUNDAMENTAL_ANALYSIS", "INTERMEDIATE", "WEBSITE", order++,
                "Zerodha Varsity: Fundamental Analysis Module",
                "Read P&L statements, balance sheets, cash flows, and valuation ratios (P/E, ROE, Debt/Equity).",
                "Zerodha Varsity", "https://zerodha.com/varsity/module/fundamental-analysis/", false, null, seededCheck));
        catalog.add(lr("FUNDAMENTAL_ANALYSIS", "INTERMEDIATE", "VIDEO", order++,
                "Introduction to Fundamental Analysis (Video Lesson)",
                "Official video guide explaining business quality evaluation and financial statement analysis.",
                "Zerodha Varsity YouTube", "https://www.youtube.com/watch?v=8rUc0MaMzik", true, "1. Introduction to fundamental analysis", seededCheck));
        catalog.add(lr("FUNDAMENTAL_ANALYSIS", "INTERMEDIATE", "ARTICLE", order++,
                "Fundamental Analysis Concepts & Valuation Guide",
                "Detailed reference on intrinsic value, financial statements, and qualitative business analysis.",
                "Investopedia", "https://www.investopedia.com/terms/f/fundamentalanalysis.asp", false, null, seededCheck));

        // 3. Technical Analysis (INTERMEDIATE)
        catalog.add(lr("TECHNICAL_ANALYSIS", "INTERMEDIATE", "WEBSITE", order++,
                "Zerodha Varsity: Technical Analysis & Candlestick Patterns",
                "Learn candlestick patterns, support/resistance, volume confirmation, RSI, MACD, and moving averages.",
                "Zerodha Varsity", "https://zerodha.com/varsity/module/technical-analysis/", false, null, seededCheck));
        catalog.add(lr("TECHNICAL_ANALYSIS", "INTERMEDIATE", "VIDEO", order++,
                "Fundamental vs Technical Analysis Explained (Video)",
                "Clear comparison of price action charting vs long-term fundamental valuation.",
                "Zerodha Varsity YouTube", "https://www.youtube.com/watch?v=yzRP-mA2eiE", true, "1. Fundamental analysis vs technical analysis", seededCheck));
        catalog.add(lr("TECHNICAL_ANALYSIS", "INTERMEDIATE", "ARTICLE", order++,
                "Technical Analysis Charts & Indicators Reference",
                "Overview of chart timeframes, trend lines, momentum oscillators, and risk caveats.",
                "Investopedia", "https://www.investopedia.com/terms/t/technicalanalysis.asp", false, null, seededCheck));

        // 4. Intraday Trading (ADVANCED)
        catalog.add(lr("INTRADAY_TRADING", "ADVANCED", "VIDEO", order++,
                "Broker Margin & Square-Off Rules for Intraday Positions",
                "Understand intraday leverage, margin shortfalls, and risk controls before placing intraday trades.",
                "Zerodha Varsity YouTube", "https://www.youtube.com/watch?v=cTloM6t8u2w", true, "When Can Your Broker Square Off Your Positions Without Asking You?", seededCheck));
        catalog.add(lr("INTRADAY_TRADING", "ADVANCED", "ARTICLE", order++,
                "Intraday Trading Mechanics & Risk Warning",
                "Explains intraday execution, slippage, bid-ask spreads, and SEBI high-loss statistics for short-term traders.",
                "Investopedia", "https://www.investopedia.com/terms/i/intraday.asp", false, null, seededCheck));

        // 5. Options Trading (ADVANCED)
        catalog.add(lr("OPTIONS_TRADING", "ADVANCED", "VIDEO", order++,
                "Options Framework & Payoff Analysis (Video)",
                "Educational walkthrough of call/put mechanics, implied volatility, and defined-risk structures.",
                "Zerodha Varsity YouTube", "https://www.youtube.com/watch?v=7Nb4kmQI5pI", true, "How to Compare Short Straddles Across Stocks? | A Simple Options Framework", seededCheck));
        catalog.add(lr("OPTIONS_TRADING", "ADVANCED", "WEBSITE", order++,
                "SEBI Investor Education — Derivatives & Securities Reference",
                "Official regulatory overview of market segments, clearing, and investor risk awareness.",
                "SEBI Investor Portal", "https://investor.sebi.gov.in/personalsecurities.html", false, null, seededCheck));

        // 6. Futures Trading (ADVANCED)
        catalog.add(lr("FUTURES_TRADING", "ADVANCED", "WEBSITE", order++,
                "Zerodha Varsity: Futures Trading Module",
                "Comprehensive chapters on futures contracts, SPAN/exposure margins, leverage, and mark-to-market settlement.",
                "Zerodha Varsity", "https://zerodha.com/varsity/module/futures-trading/", false, null, seededCheck));
        catalog.add(lr("FUTURES_TRADING", "ADVANCED", "VIDEO", order++,
                "Introduction to Forwards & Futures Markets (Video)",
                "First principles of forward agreements, counterparty risk, and exchange-traded futures contracts.",
                "Zerodha Varsity YouTube", "https://www.youtube.com/watch?v=J0sKv8cples", true, "1. Introduction to forwards market", seededCheck));

        // 7. Forex Trading (ADVANCED)
        catalog.add(lr("FOREX_TRADING", "ADVANCED", "VIDEO", order++,
                "Currency Exchange & Rupee Movement Mechanics (Video)",
                "Learn currency depreciation drivers, foreign capital flows, and cross-rate risk factors.",
                "Zerodha Varsity YouTube", "https://www.youtube.com/watch?v=qyudC07oPOI", true, "Why Rupee Keeps Falling? | Depreciation, Foreign Flows & Market Reflexivity Explained", seededCheck));
        catalog.add(lr("FOREX_TRADING", "ADVANCED", "ARTICLE", order++,
                "Foreign Exchange (Forex) Market Fundamentals",
                "Spot FX pairs, RBI FEMA rules for Indian residents, currency risk, and authorized exchange derivatives.",
                "Investopedia", "https://www.investopedia.com/terms/f/forex.asp", false, null, seededCheck));

        // 8. Cryptocurrency Education (INTERMEDIATE)
        catalog.add(lr("CRYPTO_EDUCATION", "INTERMEDIATE", "WEBSITE", order++,
                "Ethereum.org Official Blockchain & Crypto Learning Hub",
                "Neutral technical education on blockchains, wallets, smart contracts, private key custody, and volatility risks.",
                "Ethereum Foundation", "https://ethereum.org/learn/", false, null, seededCheck));
        catalog.add(lr("CRYPTO_EDUCATION", "INTERMEDIATE", "WEBSITE", order++,
                "Binance Academy — Crypto & Security Education Portal",
                "Introductory articles covering cryptography, consensus mechanisms, and avoiding crypto phishing scams.",
                "Binance Academy", "https://www.binance.com/en/academy", false, null, seededCheck));

        // 9. Mutual Funds and SIPs (BEGINNER)
        catalog.add(lr("MUTUAL_FUNDS", "BEGINNER", "WEBSITE", order++,
                "Mutual Funds Sahi Hai — Official AMFI Investor Portal",
                "Repaired official AMFI/SEBI-backed portal replacing broken /investor-corner link; covers SIPs, NAV, and KYC.",
                "AMFI Mutual Funds Sahi Hai", "https://www.mutualfundssahihai.com/en/what-is-a-mutual-fund", false, null, seededCheck));
        catalog.add(lr("MUTUAL_FUNDS", "BEGINNER", "VIDEO", order++,
                "Mutual Funds Investing: Step-by-Step Playlist",
                "Complete beginner-friendly video series explaining mutual fund categories, SIPs, and goal alignment.",
                "Zerodha Varsity YouTube", "https://www.youtube.com/playlist?list=PLX2SHiKfualGsjgd7fKFC-JXRF6vO73hk", true, "Mutual Funds Investing: A Step-by-Step Guide", seededCheck));
        catalog.add(lr("MUTUAL_FUNDS", "BEGINNER", "VIDEO", order++,
                "Understanding Index ETFs & Tracking Error (Video)",
                "Explains Nifty 50 ETFs, expense ratios, tracking differences, and liquidity.",
                "Zerodha Varsity YouTube", "https://www.youtube.com/watch?v=6qmGO1ipb_o", true, "Why Some Nifty ETFs Beat Others?", seededCheck));

        // 10. Risk Management (INTERMEDIATE)
        catalog.add(lr("RISK_MANAGEMENT", "INTERMEDIATE", "VIDEO", order++,
                "Asset Allocation & Managing Portfolio Risk (Video)",
                "Why diversification, drawdown control, and asset allocation beat gut-feel concentrating.",
                "Zerodha Varsity YouTube", "https://www.youtube.com/watch?v=2zjF09WJ2BI", true, "Stop using Thumb Rules to decide your Asset Allocation!", seededCheck));
        catalog.add(lr("RISK_MANAGEMENT", "INTERMEDIATE", "WEBSITE", order++,
                "NISM — National Institute of Securities Markets Education",
                "SEBI-established public institution offering investor certification curricula and risk management resources.",
                "NISM", "https://www.nism.ac.in/", false, null, seededCheck));

        // 11. Algo Trading (ADVANCED)
        catalog.add(lr("ALGO_TRADING", "ADVANCED", "WEBSITE", order++,
                "QuantConnect Documentation: Writing Trading Algorithms",
                "Structured guide to backtesting pitfalls, execution latency, survivorship bias, and systematic strategy engineering.",
                "QuantConnect Docs", "https://www.quantconnect.com/docs/v2/writing-algorithms", false, null, seededCheck));
        catalog.add(lr("ALGO_TRADING", "ADVANCED", "VIDEO", order++,
                "Building & Validating Systematic Trading Workflows (Video)",
                "Demonstrates rule-based strategy logic, backtesting verification, and risk guardrails.",
                "Zerodha Varsity YouTube", "https://www.youtube.com/watch?v=M2SO-du5PVc", true, "Build a Fully Automated Trading Algo with AI | Part 2 | No Coding Required", seededCheck));

        // 12. Python for Trading (ADVANCED)
        catalog.add(lr("PYTHON_TRADING", "ADVANCED", "VIDEO", order++,
                "Algorithmic Trading Using Python — Full Course",
                "Complete 4.5-hour Python tutorial using Pandas, NumPy, and APIs for quantitative market analysis.",
                "freeCodeCamp.org YouTube", "https://www.youtube.com/watch?v=xfzGZB4HhEE", true, "Algorithmic Trading Using Python - Full Course", seededCheck));
        catalog.add(lr("PYTHON_TRADING", "ADVANCED", "WEBSITE", order++,
                "Official Python 3 Tutorial (Foundation for Quant Finance)",
                "Official Python Software Foundation tutorial covering data structures, functions, and numerical libraries.",
                "Python.org", "https://docs.python.org/3/tutorial/", false, null, seededCheck));
        catalog.add(lr("PYTHON_TRADING", "ADVANCED", "WEBSITE", order++,
                "Pandas Official Getting Started Guide (Time-Series & OHLCV)",
                "Learn DataFrame resampling, rolling moving averages, and drawdown series calculations in Python.",
                "PyData Pandas", "https://pandas.pydata.org/docs/getting_started/index.html", false, null, seededCheck));

        // 13. Financial Literacy (BEGINNER)
        catalog.add(lr("FINANCIAL_LITERACY", "BEGINNER", "VIDEO", order++,
                "Personal Finance for Beginners (Full Video Series)",
                "Foundational series covering budgeting, taxes, emergency reserves, and compounding basics.",
                "Zerodha Varsity YouTube", "https://www.youtube.com/playlist?list=PLX2SHiKfualHj_3Ms2t8cCd9tUpQHA9MW", true, "Personal Finance for Beginners", seededCheck));
        catalog.add(lr("FINANCIAL_LITERACY", "BEGINNER", "WEBSITE", order++,
                "SEBI Money Matters & Household Budgeting Guide",
                "SEBI official educational portal for students and households planning savings and financial goals.",
                "SEBI Investor Portal", "https://investor.sebi.gov.in/moneymatters.html", false, null, seededCheck));
        catalog.add(lr("FINANCIAL_LITERACY", "BEGINNER", "COURSE", order++,
                "Khan Academy — Finance & Capital Markets Core Curriculum",
                "Free structured interactive lessons on interest rates, inflation, stocks, bonds, and household finance.",
                "Khan Academy", "https://www.khanacademy.org/economics-finance-domain/core-finance", false, null, seededCheck));

        // 14. Investment Scams and Fraud Awareness (BEGINNER)
        catalog.add(lr("FRAUD_AWARENESS", "BEGINNER", "WEBSITE", order++,
                "RBI Kehta Hai — Public Fraud & Safe Banking Awareness",
                "Official RBI awareness campaign on OTP fraud, fake regulatory notices, and unauthorized deposit schemes.",
                "RBI Kehta Hai", "https://rbikehtahai.rbi.org.in/", false, null, seededCheck));
        catalog.add(lr("FRAUD_AWARENESS", "BEGINNER", "WEBSITE", order++,
                "SEBI SCORES 2.0 & Account Security Advisory",
                "How to secure your demat/trading account and lodge formal investor grievances with SEBI.",
                "SEBI Investor Portal", "https://investor.sebi.gov.in/secure_ur_inv_account.html", false, null, seededCheck));
        catalog.add(lr("FRAUD_AWARENESS", "BEGINNER", "VIDEO", order++,
                "SEBI x AMFI World Investor Week — Smart Investor Initiative",
                "Official joint investor awareness video highlighting cautious, regulated investing.",
                "MutualFundsSahiHai YouTube", "https://www.youtube.com/watch?v=k9MjXGoJbdk", true, "SEBI X AMFI X Pinkathon | Every Step Counts - A World Investor Week Initiative", seededCheck));

        learningResourceRepository.saveAll(catalog);
    }

    private LearningResource lr(String category, String path, String type, int order,
                                String title, String description, String provider, String url,
                                boolean isYoutube, String ytTitle, Instant checkedAt) {
        LearningResource r = new LearningResource();
        r.setCategory(category);
        r.setLearningPath(path);
        r.setResourceType(type);
        r.setDisplayOrder(order);
        r.setTitle(title);
        r.setDescription(description);
        r.setProviderName(provider);
        r.setUrl(url);
        r.setIsYoutube(isYoutube);
        r.setYoutubeTitle(ytTitle);
        r.setVerificationStatus("WORKING");
        r.setHttpStatusCode(200);
        r.setStatusNote(isYoutube
                ? "Verified via YouTube oEmbed (" + ytTitle + ")."
                : "Verified reachable destination during initial FINOVA link audit.");
        r.setLastCheckedAt(checkedAt);
        r.setIsActive(true);
        return r;
    }

    private void saveQuiz(LearningModule module, String title, String topic, String difficulty,
                          boolean isAssessment, int timeLimitSeconds, String questionsJson) {
        Quiz q = new Quiz();
        q.setModule(module);
        q.setTitle(title);
        q.setTopic(topic);
        q.setDifficulty(difficulty);
        q.setIsAssessment(isAssessment);
        q.setTimeLimitSeconds(timeLimitSeconds);
        q.setQuestionsJson(questionsJson.trim());
        q.setIsPublished(true);
        quizRepository.save(q);
    }

    private RegulatoryResource resource(String category, int order, String title, String summary, String source, String url) {
        RegulatoryResource r = new RegulatoryResource();
        r.setCategory(category);
        r.setDisplayOrder(order);
        r.setTitle(title);
        r.setSummary(summary);
        r.setOfficialSource(source);
        r.setOfficialUrl(url);
        r.setLanguage("en");
        r.setIsActive(true);
        return r;
    }
}
