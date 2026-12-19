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
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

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
import java.util.Arrays;
import java.util.Base64;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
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

    // Official 1x1 lossy WebP frame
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
                  "detectedSuspiciousContent": "Promotional trading group advertisement promising guaranteed profits.",
                  "explanation": "Screenshot exhibits guaranteed return claims without SEBI registration disclosures.",
                  "warningSigns": ["100% guaranteed daily returns claim", "Personal UPI deposit instruction"],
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
    void clamdTcpProtocolDetectsCleanEicarMaliciousAndUnavailableDaemon() throws Exception {
        // Spin up a genuine socket server implementing ClamAV zPING / zVERSION / zINSTREAM wire protocol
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
                            out.write("ClamAV 1.4.1/27481/Wed Dec 18 09:00:00 2026\0".getBytes(StandardCharsets.US_ASCII));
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

            AntivirusScannerServiceImpl realTcpClient = new AntivirusScannerServiceImpl(
                    true, "127.0.0.1", port, 2000, 5000
            );

            ScannerHealthStatusDto health = realTcpClient.checkHealth();
            assertTrue(health.daemonReachable());
            assertTrue(health.signaturesLoaded());
            assertTrue(health.engineVersion().contains("ClamAV 1.4.1/27481"));

            // Clean PNG payload
            byte[] validPng = createValidImage("png");
            AntivirusScannerService.AntivirusScanResult cleanRes = realTcpClient.scanBytes(validPng);
            assertEquals(AntivirusStatus.CLEAN, cleanRes.status());

            // Official EICAR payload
            AntivirusScannerService.AntivirusScanResult eicarRes = realTcpClient.scanBytes(
                    OFFICIAL_EICAR_SIGNATURE.getBytes(StandardCharsets.US_ASCII)
            );
            assertEquals(AntivirusStatus.MALICIOUS, eicarRes.status());
            assertEquals("Win.Test.EICAR_HDB-1", eicarRes.detectedThreat());

            pool.shutdownNow();
        }

        // Unreachable ClamAV daemon MUST return SCAN_FAILED, never CLEAN
        AntivirusScannerServiceImpl unreachableClient = new AntivirusScannerServiceImpl(
                true, "127.0.0.1", 65432, 400, 500
        );
        AntivirusScannerService.AntivirusScanResult failedRes = unreachableClient.scanBytes("hello".getBytes(StandardCharsets.UTF_8));
        assertEquals(AntivirusStatus.SCAN_FAILED, failedRes.status());
        assertFalse(unreachableClient.checkHealth().daemonReachable());
    }

    @Test
    void normalJpgPngAndWebpImagesPassAvValidationAndRunGeminiAnalysis() throws Exception {
        // 1. JPG
        MockMultipartFile jpgFile = new MockMultipartFile("file", "promo.jpg", "image/jpeg", createValidImage("jpg"));
        MvcResult jpgRes = mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(jpgFile)
                        .param("text", "Suspicious screenshot")
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("CLEAN"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.finalSecurityResult").value("CLEAN_AND_ANALYZED"))
                .andExpect(jsonPath("$.quarantined").value(false))
                .andExpect(jsonPath("$.structuralChecks.reEncodedSanitized").value(true))
                .andExpect(jsonPath("$.aiScamAnalysis.riskScore").value(84))
                .andReturn();
        String scanIdJpg = objectMapper.readTree(jpgRes.getResponse().getContentAsString()).get("scanId").asText();

        // 2. PNG
        MockMultipartFile pngFile = new MockMultipartFile("file", "alert.png", "image/png", createValidImage("png"));
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(pngFile)
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("CLEAN"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("COMPLETED"));

        // 3. WEBP (TwelveMonkeys WebP ImageIO decode + PNG re-encode)
        MockMultipartFile webpFile = new MockMultipartFile("file", "banner.webp", "image/webp", VALID_1X1_WEBP);
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(webpFile)
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("CLEAN"))
                .andExpect(jsonPath("$.fileType").value("WEBP"))
                .andExpect(jsonPath("$.structuralChecks.imageDecoded").value(true))
                .andExpect(jsonPath("$.structuralChecks.width").value(1))
                .andExpect(jsonPath("$.structuralChecks.height").value(1))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("COMPLETED"));

        // User ownership enforcement: User B cannot inspect User A's scanId
        mockMvc.perform(get("/api/protection/scam-detector/scans/" + scanIdJpg).with(authentication(userBAuth)))
                .andExpect(status().isForbidden());
    }

    @Test
    void unsupportedMimeMismatchCorruptedAndOversizedFilesAreBlockedBeforeGemini() throws Exception {
        // 4. Unsupported extension (.svg / .exe)
        MockMultipartFile svgFile = new MockMultipartFile("file", "payload.svg", "image/svg+xml", "<svg><script>alert(1)</script></svg>".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(svgFile)
                        .with(authentication(userAAuth)))
                .andExpect(status().isBadRequest());

        // 5. File with mismatched MIME / magic bytes (.png containing JPEG bytes)
        MockMultipartFile mimeMismatch = new MockMultipartFile("file", "spoof.png", "image/png", createValidImage("jpg"));
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(mimeMismatch)
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("SUSPICIOUS"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("BLOCKED"))
                .andExpect(jsonPath("$.quarantined").value(true));

        // 6. Oversized image (> 5 MB)
        byte[] oversized = new byte[5 * 1024 * 1024 + 512];
        MockMultipartFile bigFile = new MockMultipartFile("file", "huge.png", "image/png", oversized);
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(bigFile)
                        .with(authentication(userAAuth)))
                .andExpect(status().isBadRequest());

        // 7. Corrupted image (valid PNG magic bytes + garbage data)
        byte[] corruptPng = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4, 5, 6};
        MockMultipartFile corrupted = new MockMultipartFile("file", "broken.png", "image/png", corruptPng);
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(corrupted)
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("SUSPICIOUS"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("BLOCKED"))
                .andExpect(jsonPath("$.quarantined").value(true));

        // Ensure Gemini was NEVER called for any rejected/suspicious upload
        verify(geminiService, never()).generateVisionStructuredJson(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void eicarMaliciousScanQuarantinesAndBlocksGeminiAndScanFailedIsNeverClean() throws Exception {
        // 8. EICAR detected by ClamAV -> MALICIOUS, quarantined, Gemini NEVER called
        when(antivirusScannerService.scanBytes(any())).thenReturn(
                new AntivirusScannerService.AntivirusScanResult(
                        AntivirusStatus.MALICIOUS, "Win.Test.EICAR_HDB-1", "ClamAV 1.4.1/27481", "Found"
                )
        );
        MockMultipartFile eicarImg = new MockMultipartFile(
                "file", "eicar-test.png", "image/png", OFFICIAL_EICAR_SIGNATURE.getBytes(StandardCharsets.US_ASCII)
        );
        MvcResult malRes = mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(eicarImg)
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("MALICIOUS"))
                .andExpect(jsonPath("$.detectedThreat").value("Win.Test.EICAR_HDB-1"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("BLOCKED"))
                .andExpect(jsonPath("$.quarantined").value(true))
                .andExpect(jsonPath("$.securityNotice").value(FileSecurityServiceImpl.MSG_MALICIOUS))
                .andReturn();

        String scanId = objectMapper.readTree(malRes.getResponse().getContentAsString()).get("scanId").asText();
        FileSecurityScan persisted = scanRepository.findByScanId(scanId).orElseThrow();
        assertNotNull(persisted.getQuarantinePath());
        assertTrue(Files.exists(Path.of(persisted.getQuarantinePath())));
        Files.deleteIfExists(Path.of(persisted.getQuarantinePath()));

        // 9. Antivirus service unavailable -> SCAN_FAILED, NOT_RUN, NEVER CLEAN
        when(antivirusScannerService.scanBytes(any())).thenReturn(
                new AntivirusScannerService.AntivirusScanResult(
                        AntivirusStatus.SCAN_FAILED, null, "ClamAV", "Connection refused"
                )
        );
        MockMultipartFile validPng = new MockMultipartFile("file", "clean.png", "image/png", createValidImage("png"));
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(validPng)
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("SCAN_FAILED"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("NOT_RUN"))
                .andExpect(jsonPath("$.finalSecurityResult").value("REJECTED_SCAN_UNAVAILABLE"))
                .andExpect(jsonPath("$.securityNotice").value(FileSecurityServiceImpl.MSG_SCAN_FAILED));

        verify(geminiService, never()).generateVisionStructuredJson(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void geminiUnavailableAfterCleanScanReportsAiFailedWithoutMaskingSecurityStatus() throws Exception {
        // 10. Antivirus CLEAN, image valid, Gemini API unavailable -> CLEAN + AI FAILED
        when(geminiService.generateVisionStructuredJson(
                anyLong(), eq("SCAM_IMAGE_VISION_AI"), anyString(), any(byte[].class), anyString(), anyString(),
                any(), any(), any(), any(), any(), any()
        )).thenThrow(new GeminiIntegrationException(
                HttpStatus.SERVICE_UNAVAILABLE, "GEMINI_API_KEY_MISSING", "Gemini API unavailable"
        ));

        MockMultipartFile pngFile = new MockMultipartFile("file", "safe-shot.png", "image/png", createValidImage("png"));
        mockMvc.perform(multipart("/api/protection/scam-detector/scan-image")
                        .file(pngFile)
                        .with(authentication(userAAuth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.antivirusStatus").value("CLEAN"))
                .andExpect(jsonPath("$.aiAnalysisStatus").value("FAILED"))
                .andExpect(jsonPath("$.finalSecurityResult").value("CLEAN_AI_UNAVAILABLE"))
                .andExpect(jsonPath("$.aiScamAnalysis.errorMessage").value("Gemini API unavailable"));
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
