package com.finova;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.dto.protection.SecurityScanDtos.AntivirusStatus;
import com.finova.dto.protection.SecurityScanDtos.ScannerHealthStatusDto;
import com.finova.entity.FileSecurityScan;
import com.finova.entity.Role;
import com.finova.entity.User;
import com.finova.entity.enums.RoleType;
import com.finova.exception.GeminiIntegrationException;
import com.finova.repository.FileSecurityScanRepository;
import com.finova.repository.RoleRepository;
import com.finova.repository.UserRepository;
import com.finova.security.UserPrincipal;
import com.finova.service.AntivirusScannerService;
import com.finova.service.GeminiService;
import com.finova.service.impl.AntivirusScannerServiceImpl;
import com.finova.service.impl.FileSecurityServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
class FileSecurityScannerSuiteTest {

    private static final String OFFICIAL_EICAR_SIGNATURE =
            "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";

    private static final byte[] VALID_1X1_WEBP = Base64.getDecoder().decode(
            "UklGRiQAAABXRUJQVlA4IBgAAAAwAQCdASoBAAEAAwA0JaQAA3AA/vuUAAA="
    );

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private FileSecurityScanRepository scanRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockBean
    private AntivirusScannerService antivirusScannerService;

    @MockBean
    private GeminiService geminiService;

    private Authentication userAAuth;
    private Authentication userBAuth;

    @BeforeEach
    void setupUsers() throws Exception {
        Role studentRole = roleRepository.findByName(RoleType.ROLE_STUDENT)
                .orElseGet(() -> roleRepository.save(Role.builder().name(RoleType.ROLE_STUDENT).description("Student").build()));

        String suffix = String.valueOf(System.nanoTime());
        User userA = User.builder()
                .email("sec-a-" + suffix + "@finova.com")
                .fullName("Security User A")
                .password(passwordEncoder.encode("Test@1234"))
                .isActive(true)
                .isVerified(true)
                .roles(Set.of(studentRole))
                .build();
        userA.setEmailVerified(true);
        userA.setAccountStatus("ACTIVE");
        userA = userRepository.save(userA);

        User userB = User.builder()
                .email("sec-b-" + suffix + "@finova.com")
                .fullName("Security User B")
                .password(passwordEncoder.encode("Test@1234"))
                .isActive(true)
                .isVerified(true)
                .roles(Set.of(studentRole))
                .build();
        userB.setEmailVerified(true);
        userB.setAccountStatus("ACTIVE");
        userB = userRepository.save(userB);

        UserPrincipal pa = UserPrincipal.create(userA);
        UserPrincipal pb = UserPrincipal.create(userB);
        userAAuth = new UsernamePasswordAuthenticationToken(pa, null, pa.getAuthorities());
        userBAuth = new UsernamePasswordAuthenticationToken(pb, null, pb.getAuthorities());

        when(geminiService.getConfiguredModel()).thenReturn("gemini-3.1-flash-lite");
        when(antivirusScannerService.checkHealth()).thenReturn(
                new ScannerHealthStatusDto(true, true, true, "ClamAV 1.4.1/27481", "localhost", 3310, "Ready")
        );
        when(antivirusScannerService.scanBytes(any())).thenReturn(
                new AntivirusScannerService.AntivirusScanResult(
                        AntivirusStatus.CLEAN, null, "ClamAV 1.4.1/27481", FileSecurityServiceImpl.MSG_CLEAN
                )
        );

        JsonNode mockVisionJson = objectMapper.readTree("""
                {
                  "detectedSuspiciousContent": "Fake investment advertisement promising guaranteed profits.",
                  "explanation": "Advertisement makes unrealistic guaranteed-return claims and requests direct UPI payments.",
                  "warningSigns": ["100% guaranteed daily profit", "Personal UPI deposit instruction"],
                  "riskScore": 84,
                  "riskCategory": "CRITICAL",
                  "recommendedActions": ["Do not send funds via UPI", "Verify entity on SEBI portal"],
                  "extractedText": "VIP Trading Group - 100% Guaranteed Daily Return"
                }
                """);
        when(geminiService.generateVisionStructuredJson(
                anyLong(), eq("SCAM_IMAGE_VISION_AI"), anyString(), any(byte[].class), anyString(), anyString(),
                any(), any(), any(), any(), any(), any()
        )).thenReturn(mockVisionJson);
    }

    @Test
    void clamdAndCloudmersiveMultiProviderFailClosedBehaviorVerified() throws Exception {
        // 1. Test real ClamAV TCP wire protocol (zPING / zVERSION / zINSTREAM)
        try (ServerSocket server = new ServerSocket(0)) {
            int port = server.getLocalPort();
            ExecutorService pool = Executors.newSingleThreadExecutor();
            pool.submit(() -> {
                while (!server.isClosed()) {
                    try (Socket client = server.accept()) {
                        InputStream in = client.getInputStream();
                        OutputStream out = client.getOutputStream();
                        String cmd = readUntilNull(in);
                        if ("zPING".equals(cmd)) {
                            out.write("PONG\0".getBytes(StandardCharsets.US_ASCII));
                        } else if ("zVERSION".equals(cmd)) {
                            out.write("ClamAV 1.4.1/27481/Sat Dec 19 18:00:00 2026\0".getBytes(StandardCharsets.US_ASCII));
                        } else if ("zINSTREAM".equals(cmd)) {
                            ByteArrayOutputStream payload = new ByteArrayOutputStream();
                            while (true) {
                                byte[] lenBytes = in.readNBytes(4);
                                if (lenBytes.length < 4) break;
                                int chunkLen = ByteBuffer.wrap(lenBytes).getInt();
                                if (chunkLen == 0) break;
                                payload.write(in.readNBytes(chunkLen));
                            }
                            String asText = payload.toString(StandardCharsets.ISO_8859_1);
                            if (asText.contains(OFFICIAL_EICAR_SIGNATURE)) {
                                out.write("stream: Win.Test.EICAR_HDB-1 FOUND\0".getBytes(StandardCharsets.US_ASCII));
                            } else {
                                out.write("stream: OK\0".getBytes(StandardCharsets.US_ASCII));
                            }
                        }
                        out.flush();
                    } catch (Exception ignored) {
                    }
                }
            });

            AntivirusScannerServiceImpl clamClient = new AntivirusScannerServiceImpl(
                    true, "127.0.0.1", port, 2000, 5000
            );
            assertTrue(clamClient.checkHealth().daemonReachable());
            assertEquals(AntivirusStatus.CLEAN, clamClient.scanBytes(createValidImage("png")).status());

            AntivirusScannerService.AntivirusScanResult eicarRes = clamClient.scanBytes(
                    OFFICIAL_EICAR_SIGNATURE.getBytes(StandardCharsets.US_ASCII)
            );
            assertEquals(AntivirusStatus.MALICIOUS, eicarRes.status());
            assertEquals("Win.Test.EICAR_HDB-1", eicarRes.detectedThreat());

            pool.shutdownNow();
        }

        // 2. Test Cloudmersive HTTPS fallback when ClamAV is unreachable (Render free/starter compatibility)
        RestTemplate mockRest = new RestTemplate();
        MockRestServiceServer cloudServer = MockRestServiceServer.bindTo(mockRest).build();
        AntivirusScannerServiceImpl autoWithCloudmersive = new AntivirusScannerServiceImpl(
                true, "AUTO", "127.0.0.1", 65432,
                "cm-test-key-12345", "https://api.cloudmersive.com/virus/scan/file",
                mockRest, objectMapper
        );
        cloudServer.expect(requestTo("https://api.cloudmersive.com/virus/scan/file"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Apikey", "cm-test-key-12345"))
                .andRespond(withSuccess("{\"CleanResult\":true,\"FoundViruses\":[]}", MediaType.APPLICATION_JSON));
        cloudServer.expect(requestTo("https://api.cloudmersive.com/virus/scan/file"))
                .andRespond(withSuccess("{\"CleanResult\":false,\"FoundViruses\":[{\"FileName\":\"eicar.png\",\"VirusName\":\"Eicar-Test-Signature\"}]}", MediaType.APPLICATION_JSON));

        assertEquals(AntivirusStatus.CLEAN, autoWithCloudmersive.scanBytes(createValidImage("png")).status());
        AntivirusScannerService.AntivirusScanResult cloudMal = autoWithCloudmersive.scanBytes(
                OFFICIAL_EICAR_SIGNATURE.getBytes(StandardCharsets.US_ASCII)
        );
        assertEquals(AntivirusStatus.MALICIOUS, cloudMal.status());
        assertEquals("Eicar-Test-Signature", cloudMal.detectedThreat());
        cloudServer.verify();

        // Cloudmersive auth error (401), quota exhaustion (429), upstream error (503), and malformed JSON -> ALL must return SCAN_FAILED
        cloudServer.reset();
        cloudServer.expect(requestTo("https://api.cloudmersive.com/virus/scan/file"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("{\"Message\":\"Invalid Apikey\"}"));
        cloudServer.expect(requestTo("https://api.cloudmersive.com/virus/scan/file"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("{\"Message\":\"Quota exceeded\"}"));
        cloudServer.expect(requestTo("https://api.cloudmersive.com/virus/scan/file"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE).body("Service Unavailable"));
        cloudServer.expect(requestTo("https://api.cloudmersive.com/virus/scan/file"))
                .andRespond(withSuccess("{\"Status\":\"Unexpected\"}", MediaType.APPLICATION_JSON));

        AntivirusScannerService.AntivirusScanResult authFail = autoWithCloudmersive.scanBytes(createValidImage("png"));
        assertEquals(AntivirusStatus.SCAN_FAILED, authFail.status());
        assertTrue(authFail.detailMessage().contains("authentication failed"));

        AntivirusScannerService.AntivirusScanResult quotaFail = autoWithCloudmersive.scanBytes(createValidImage("png"));
        assertEquals(AntivirusStatus.SCAN_FAILED, quotaFail.status());
        assertTrue(quotaFail.detailMessage().contains("quota"));

        AntivirusScannerService.AntivirusScanResult svcFail = autoWithCloudmersive.scanBytes(createValidImage("png"));
        assertEquals(AntivirusStatus.SCAN_FAILED, svcFail.status());

        AntivirusScannerService.AntivirusScanResult malformedFail = autoWithCloudmersive.scanBytes(createValidImage("png"));
        assertEquals(AntivirusStatus.SCAN_FAILED, malformedFail.status());
        cloudServer.verify();

        // 3. Empty CLAMAV_HOST AND no Cloudmersive -> fail fast as SCAN_FAILED (never assume localhost)
        AntivirusScannerServiceImpl emptyHost = new AntivirusScannerServiceImpl(
                true, "", 3310, 400, 500
        );
        AntivirusScannerService.AntivirusScanResult noScannerRes = emptyHost.scanBytes("hello".getBytes(StandardCharsets.UTF_8));
        assertEquals(AntivirusStatus.SCAN_FAILED, noScannerRes.status());
        assertTrue(noScannerRes.detailMessage().contains("No ClamAV host configured"));
        assertFalse(emptyHost.checkHealth().daemonReachable());
    }

    @Test
    void normalPngJpgWebpAndFakeInvestmentAdPassAvAndComputeRealGeminiRiskScore() throws Exception {
        // Normal JPG + Fake Investment Ad
        MockMultipartFile jpgFile = new MockMultipartFile("file", "fake-ad.jpg", "image/jpeg", createValidImage("jpg"));
        MvcResult jpgRes = mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(jpgFile)
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("CLEAN"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.finalSecurityResult").value("CLEAN_AND_ANALYZED"))
                .andExpect(jsonPath("$.riskScore").value(84))
                .andExpect(jsonPath("$.riskCategory").value("CRITICAL"))
                .andExpect(jsonPath("$.scamDetected").value(true))
                .andExpect(jsonPath("$.aiScamAnalysis.extractedText").value("VIP Trading Group - 100% Guaranteed Daily Return"))
                .andReturn();
        String scanIdJpg = objectMapper.readTree(jpgRes.getResponse().getContentAsString()).get("scanId").asText();

        // Normal PNG (low risk response from Gemini)
        JsonNode lowRiskJson = objectMapper.readTree("""
                {
                  "detectedSuspiciousContent": "Ordinary receipt screenshot with no investment scam indicators.",
                  "explanation": "No promised returns or fraudulent payment instructions found.",
                  "warningSigns": [],
                  "riskScore": 8,
                  "riskCategory": "LOW",
                  "recommendedActions": ["Verify merchant before payment"],
                  "extractedText": "Coffee Shop Invoice Rs 150"
                }
                """);
        when(geminiService.generateVisionStructuredJson(
                anyLong(), eq("SCAM_IMAGE_VISION_AI"), anyString(), any(byte[].class), anyString(), anyString(),
                any(), any(), any(), any(), any(), any()
        )).thenReturn(lowRiskJson);

        MockMultipartFile pngFile = new MockMultipartFile("file", "normal.png", "image/png", createValidImage("png"));
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(pngFile)
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("CLEAN"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.riskScore").value(8))
                .andExpect(jsonPath("$.riskCategory").value("LOW"))
                .andExpect(jsonPath("$.scamDetected").value(false));

        // Normal WEBP
        MockMultipartFile webpFile = new MockMultipartFile("file", "banner.webp", "image/webp", VALID_1X1_WEBP);
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(webpFile)
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("CLEAN"))
                .andExpect(jsonPath("$.fileType").value("WEBP"));

        // Verify User B cannot read User A's scan record
        mockMvc.perform(get("/api/protection/scam-detector/scans/" + scanIdJpg).with(authentication(userBAuth)))
                .andExpect(status().isForbidden());
    }

    @Test
    void corruptedMimeMismatchAndUnsupportedFilesAreBlockedWithNullRiskScoreBeforeGemini() throws Exception {
        // Unsupported extension (.svg)
        MockMultipartFile svgFile = new MockMultipartFile("file", "payload.svg", "image/svg+xml", "<svg><script>alert(1)</script></svg>".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(svgFile)
                        .with(authentication(userAAuth)))
                .andExpect(status().isBadRequest());

        // Corrupted PNG -> SUSPICIOUS, riskScore NULL, quarantined
        byte[] corruptPng = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4, 5, 6};
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(new MockMultipartFile("file", "broken.png", "image/png", corruptPng))
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("SUSPICIOUS"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("BLOCKED"))
                .andExpect(jsonPath("$.finalSecurityResult").value("SUSPICIOUS_BLOCKED"))
                .andExpect(jsonPath("$.riskScore").value(nullValue()))
                .andExpect(jsonPath("$.riskCategory").value("SUSPICIOUS"))
                .andExpect(jsonPath("$.quarantined").value(true));

        verify(geminiService, never()).generateVisionStructuredJson(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void eicarQuarantinedAndScanFailedReturnsUnknownWithNullRiskScoreNeverLowRisk() throws Exception {
        // 1. EICAR -> MALICIOUS, riskScore NULL, CRITICAL_MALWARE, quarantined, Gemini NEVER called
        when(antivirusScannerService.scanBytes(any())).thenReturn(
                new AntivirusScannerService.AntivirusScanResult(
                        AntivirusStatus.MALICIOUS, "Win.Test.EICAR_HDB-1", "ClamAV 1.4.1/27481", "Found"
                )
        );
        MvcResult malRes = mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(new MockMultipartFile("file", "eicar.png", "image/png", OFFICIAL_EICAR_SIGNATURE.getBytes(StandardCharsets.US_ASCII)))
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("MALICIOUS"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("BLOCKED"))
                .andExpect(jsonPath("$.finalSecurityResult").value("MALICIOUS_BLOCKED"))
                .andExpect(jsonPath("$.riskScore").value(nullValue()))
                .andExpect(jsonPath("$.riskCategory").value("CRITICAL_MALWARE"))
                .andExpect(jsonPath("$.quarantined").value(true))
                .andReturn();

        String malScanId = objectMapper.readTree(malRes.getResponse().getContentAsString()).get("scanId").asText();
        FileSecurityScan persistedMal = scanRepository.findByScanId(malScanId).orElseThrow();
        assertNull(persistedMal.getRiskScore());
        assertNotNull(persistedMal.getQuarantinePath());
        assertTrue(Files.exists(Path.of(persistedMal.getQuarantinePath())));
        Files.deleteIfExists(Path.of(persistedMal.getQuarantinePath()));

        // 2. ClamAV unavailable -> SCAN_FAILED, finalSecurityResult UNKNOWN, riskScore NULL (NEVER 0 / LOW RISK!)
        when(antivirusScannerService.scanBytes(any())).thenReturn(
                new AntivirusScannerService.AntivirusScanResult(
                        AntivirusStatus.SCAN_FAILED, null, "Unavailable (ClamAV Offline)", "Connection refused"
                )
        );
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(new MockMultipartFile("file", "ad.png", "image/png", createValidImage("png")))
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("SCAN_FAILED"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("NOT_RUN"))
                .andExpect(jsonPath("$.finalSecurityResult").value("UNKNOWN"))
                .andExpect(jsonPath("$.riskScore").value(nullValue()))
                .andExpect(jsonPath("$.riskCategory").value("UNKNOWN"))
                .andExpect(jsonPath("$.securityNotice").value(FileSecurityServiceImpl.MSG_SCAN_FAILED));

        verify(geminiService, never()).generateVisionStructuredJson(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void geminiUnavailableOrInvalidKeyLeavesRiskScoreNullAndNeverShowsLowRisk() throws Exception {
        // Gemini API unavailable (503) -> CLEAN AV + FAILED Gemini + null riskScore
        when(geminiService.generateVisionStructuredJson(
                anyLong(), eq("SCAM_IMAGE_VISION_AI"), anyString(), any(byte[].class), anyString(), anyString(),
                any(), any(), any(), any(), any(), any()
        )).thenThrow(new GeminiIntegrationException(
                HttpStatus.SERVICE_UNAVAILABLE, "GEMINI_API_KEY_MISSING", "Gemini API unavailable"
        ));

        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(new MockMultipartFile("file", "safe1.png", "image/png", createValidImage("png")))
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("CLEAN"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("FAILED"))
                .andExpect(jsonPath("$.finalSecurityResult").value("AI_ANALYSIS_UNAVAILABLE"))
                .andExpect(jsonPath("$.riskScore").value(nullValue()))
                .andExpect(jsonPath("$.riskCategory").value("AI_ANALYSIS_UNAVAILABLE"))
                .andExpect(jsonPath("$.aiScamAnalysis.riskScore").value(nullValue()));

        // Invalid Gemini API key (502) -> CLEAN AV + FAILED Gemini + null riskScore
        when(geminiService.generateVisionStructuredJson(
                anyLong(), eq("SCAM_IMAGE_VISION_AI"), anyString(), any(byte[].class), anyString(), anyString(),
                any(), any(), any(), any(), any(), any()
        )).thenThrow(new GeminiIntegrationException(
                HttpStatus.BAD_GATEWAY, "GEMINI_INVALID_API_KEY",
                "Google Gemini rejected the backend API key. Verify GEMINI_API_KEY configuration on the server."
        ));

        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(new MockMultipartFile("file", "safe2.png", "image/png", createValidImage("png")))
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("CLEAN"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("FAILED"))
                .andExpect(jsonPath("$.finalSecurityResult").value("AI_ANALYSIS_UNAVAILABLE"))
                .andExpect(jsonPath("$.riskScore").value(nullValue()))
                .andExpect(jsonPath("$.riskCategory").value("AI_ANALYSIS_UNAVAILABLE"));
    }

    private static byte[] createValidImage(String format) throws Exception {
        BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 32, 32);
        g.setColor(Color.MAGENTA);
        g.drawString("F", 10, 20);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(img, format, out));
        return out.toByteArray();
    }

    private static String readUntilNull(InputStream in) throws Exception {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == 0) break;
            buf.write(b);
        }
        return buf.toString(StandardCharsets.US_ASCII);
    }
}
