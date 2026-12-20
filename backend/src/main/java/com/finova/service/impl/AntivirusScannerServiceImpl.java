package com.finova.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.dto.protection.SecurityScanDtos.AntivirusStatus;
import com.finova.dto.protection.SecurityScanDtos.ScannerHealthStatusDto;
import com.finova.service.AntivirusScannerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Multi-provider fail-closed malware scanning engine.
 * - Supports isolated ClamAV daemon (clamd) via TCP zPING/zVERSION/zINSTREAM.
 * - Supports Cloudmersive Virus Scan API over HTTPS (port 443) for single-container
 *   Render deployments where clamd cannot run in-memory.
 * - Strictly fail-closed: unreachable or failed engines ALWAYS return SCAN_FAILED.
 */
@Service
public class AntivirusScannerServiceImpl implements AntivirusScannerService {

    private static final Logger log = LoggerFactory.getLogger(AntivirusScannerServiceImpl.class);
    private static final int CHUNK_SIZE = 8192;

    private final boolean enabled;
    private final String provider;
    private final String host;
    private final int port;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;
    private final String cloudmersiveApiKey;
    private final String cloudmersiveUrl;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Autowired
    public AntivirusScannerServiceImpl(
            @Value("${app.security.scanner.enabled:true}") boolean enabled,
            @Value("${app.security.scanner.provider:AUTO}") String provider,
            @Value("${app.security.scanner.host:}") String host,
            @Value("${app.security.scanner.port:3310}") int port,
            @Value("${app.security.scanner.connect-timeout-ms:5000}") int connectTimeoutMs,
            @Value("${app.security.scanner.read-timeout-ms:20000}") int readTimeoutMs,
            @Value("${app.security.scanner.cloudmersive-api-key:}") String cloudmersiveApiKey,
            @Value("${app.security.scanner.cloudmersive-url:https://api.cloudmersive.com/virus/scan/file}") String cloudmersiveUrl,
            ObjectMapper objectMapper
    ) {
        this.enabled = enabled;
        this.provider = provider != null ? provider.trim().toUpperCase(Locale.ROOT) : "AUTO";
        this.host = host != null ? host.trim() : "";
        this.port = port;
        this.connectTimeoutMs = Math.max(400, connectTimeoutMs);
        this.readTimeoutMs = Math.max(800, readTimeoutMs);
        this.cloudmersiveApiKey = cloudmersiveApiKey != null ? cloudmersiveApiKey.trim() : "";
        this.cloudmersiveUrl = cloudmersiveUrl != null ? cloudmersiveUrl.trim() : "https://api.cloudmersive.com/virus/scan/file";
        this.restTemplate = buildHttpClient(this.connectTimeoutMs, this.readTimeoutMs);
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    /**
     * Backward-compatible constructor for direct ClamAV TCP unit tests.
     */
    public AntivirusScannerServiceImpl(
            boolean enabled,
            String host,
            int port,
            int connectTimeoutMs,
            int readTimeoutMs
    ) {
        this(enabled, "CLAMAV", host, port, connectTimeoutMs, readTimeoutMs, "",
                "https://api.cloudmersive.com/virus/scan/file", new ObjectMapper());
    }

    /**
     * Test constructor allowing injection of MockRestServiceServer-backed RestTemplate for Cloudmersive tests.
     */
    public AntivirusScannerServiceImpl(
            boolean enabled,
            String provider,
            String host,
            int port,
            String cloudmersiveApiKey,
            String cloudmersiveUrl,
            RestTemplate restTemplate,
            ObjectMapper objectMapper
    ) {
        this.enabled = enabled;
        this.provider = provider != null ? provider.trim().toUpperCase(Locale.ROOT) : "AUTO";
        this.host = host != null ? host.trim() : "";
        this.port = port;
        this.connectTimeoutMs = 2000;
        this.readTimeoutMs = 5000;
        this.cloudmersiveApiKey = cloudmersiveApiKey != null ? cloudmersiveApiKey.trim() : "";
        this.cloudmersiveUrl = cloudmersiveUrl != null ? cloudmersiveUrl.trim() : "https://api.cloudmersive.com/virus/scan/file";
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    private static RestTemplate buildHttpClient(int connectMs, int readMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Math.min(connectMs, 8000));
        factory.setReadTimeout(Math.min(readMs, 25000));
        return new RestTemplate(factory);
    }

    @Override
    public ScannerHealthStatusDto checkHealth() {
        if (!enabled) {
            return new ScannerHealthStatusDto(
                    false, false, false, "Disabled", host, port,
                    "Antivirus scanner is disabled (CLAMAV_ENABLED=false)."
            );
        }

        if (!"CLOUDMERSIVE".equals(provider) && !host.isBlank()) {
            try {
                String pingReply = sendSimpleCommand("zPING\0");
                if ("PONG".equalsIgnoreCase(pingReply)) {
                    String versionReply = sendSimpleCommand("zVERSION\0");
                    boolean signaturesLoaded = parseSignaturesLoaded(versionReply);
                    String msg = signaturesLoaded
                            ? "ClamAV daemon reachable with loaded malware signatures."
                            : "ClamAV daemon responded, but signature database version could not be verified.";
                    return new ScannerHealthStatusDto(
                            true, true, signaturesLoaded,
                            versionReply.isBlank() ? "ClamAV" : versionReply,
                            host, port, msg
                    );
                }
            } catch (IOException ex) {
                log.warn("ClamAV health check failed for {}:{}: {}", host, port, ex.getMessage());
            }
        }

        if (!"CLAMAV".equals(provider) && isCloudmersiveConfigured()) {
            String msg = host.isBlank()
                    ? "Cloudmersive Virus Scan API configured over HTTPS (443)."
                    : "Configured ClamAV host unreachable; Cloudmersive HTTPS antivirus API is active.";
            return new ScannerHealthStatusDto(
                    true, true, true,
                    "Cloudmersive Cloud AV (HTTPS 443)",
                    "api.cloudmersive.com", 443,
                    msg
            );
        }

        String diag = host.isBlank()
                ? buildUnavailableDiagnostics("CLAMAV_HOST is not configured")
                : buildUnavailableDiagnostics("Connection refused or timed out");
        return new ScannerHealthStatusDto(
                true, false, false, "Unavailable", host, port, diag
        );
    }

    @Override
    public AntivirusScanResult scanBytes(byte[] content) {
        if (content == null || content.length == 0) {
            return new AntivirusScanResult(
                    AntivirusStatus.SCAN_FAILED, null, "Unavailable",
                    "Empty content cannot be scanned."
            );
        }
        if (!enabled) {
            return new AntivirusScanResult(
                    AntivirusStatus.SCAN_FAILED, null, "Scanner Disabled",
                    "Security scan could not be completed. Antivirus scanner is disabled."
            );
        }

        if ("CLOUDMERSIVE".equals(provider)) {
            return scanViaCloudmersive(content);
        }

        String clamReason = null;
        if (!host.isBlank()) {
            String engineVersion = "ClamAV";
            try {
                try {
                    String v = sendSimpleCommand("zVERSION\0");
                    if (!v.isBlank()) {
                        engineVersion = v;
                    }
                } catch (IOException ignored) {
                }

                String scanReply = streamBytesToClamd(content);
                AntivirusScanResult clamRes = interpretClamdReply(scanReply, engineVersion);
                if (clamRes.status() != AntivirusStatus.SCAN_FAILED || "CLAMAV".equals(provider)) {
                    return clamRes;
                }
                clamReason = clamRes.detailMessage();
            } catch (IOException ex) {
                clamReason = ex.getMessage();
                log.warn("ClamAV scan failed ({}:{}): {}", host, port, ex.getMessage());
            }
        } else {
            clamReason = "CLAMAV_HOST not set";
        }

        if (!"CLAMAV".equals(provider) && isCloudmersiveConfigured()) {
            return scanViaCloudmersive(content);
        }

        return new AntivirusScanResult(
                AntivirusStatus.SCAN_FAILED,
                null,
                "Unavailable (ClamAV Offline)",
                buildUnavailableDiagnostics(clamReason)
        );
    }

    private AntivirusScanResult scanViaCloudmersive(byte[] content) {
        if (!isCloudmersiveConfigured()) {
            return new AntivirusScanResult(
                    AntivirusStatus.SCAN_FAILED, null, "Cloudmersive (Unconfigured)",
                    "CLOUDMERSIVE_API_KEY is missing or unconfigured."
            );
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            headers.set("Apikey", cloudmersiveApiKey);

            ByteArrayResource fileResource = new ByteArrayResource(content) {
                @Override
                public String getFilename() {
                    return "upload-scan.bin";
                }
            };

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("inputFile", fileResource);

            ResponseEntity<String> response = restTemplate.exchange(
                    cloudmersiveUrl, HttpMethod.POST, new HttpEntity<>(body, headers), String.class
            );

            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null || response.getBody().isBlank()) {
                return new AntivirusScanResult(
                        AntivirusStatus.SCAN_FAILED, null, "Cloudmersive Cloud AV",
                        "Cloudmersive API returned an empty or unsuccessful response (HTTP " + response.getStatusCode().value() + ")."
                );
            }

            JsonNode root = objectMapper.readTree(response.getBody());
            if (root == null || !root.has("CleanResult") || !root.get("CleanResult").isBoolean()) {
                return new AntivirusScanResult(
                        AntivirusStatus.SCAN_FAILED, null, "Cloudmersive Cloud AV",
                        "Cloudmersive API returned a malformed scan payload without CleanResult."
                );
            }

            boolean clean = root.get("CleanResult").asBoolean();
            if (clean) {
                return new AntivirusScanResult(
                        AntivirusStatus.CLEAN, null, "Cloudmersive Cloud AV",
                        FileSecurityServiceImpl.MSG_CLEAN
                );
            }

            JsonNode viruses = root.path("FoundViruses");
            String threat = "Malware.Detected";
            if (viruses.isArray() && !viruses.isEmpty()) {
                threat = viruses.get(0).path("VirusName").asText("Malware.Detected");
            }
            return new AntivirusScanResult(
                    AntivirusStatus.MALICIOUS, threat, "Cloudmersive Cloud AV",
                    "Known malware signature detected: " + threat
            );
        } catch (HttpClientErrorException | HttpServerErrorException ex) {
            int code = ex.getStatusCode().value();
            String msg;
            if (code == 401 || code == 403) {
                msg = "Cloudmersive API authentication failed (HTTP " + code + "). Verify CLOUDMERSIVE_API_KEY in Render.";
            } else if (code == 429) {
                msg = "Cloudmersive API quota or rate limit exceeded (HTTP 429).";
            } else {
                msg = "Cloudmersive antivirus service returned HTTP " + code + ".";
            }
            log.warn("Cloudmersive AV HTTP failure status={}", code);
            return new AntivirusScanResult(
                    AntivirusStatus.SCAN_FAILED, null, "Cloudmersive Cloud AV", msg
            );
        } catch (ResourceAccessException ex) {
            log.warn("Cloudmersive AV timeout/network failure: {}", ex.getMessage());
            return new AntivirusScanResult(
                    AntivirusStatus.SCAN_FAILED, null, "Cloudmersive Cloud AV",
                    "Cloudmersive antivirus service timed out or could not be reached."
            );
        } catch (Exception ex) {
            log.warn("Cloudmersive AV scan failed: {}", ex.getClass().getSimpleName());
            return new AntivirusScanResult(
                    AntivirusStatus.SCAN_FAILED, null, "Cloudmersive Cloud AV",
                    "Cloudmersive antivirus scan could not be completed."
            );
        }
    }

    private boolean isCloudmersiveConfigured() {
        if (cloudmersiveApiKey.isBlank()) return false;
        String lower = cloudmersiveApiKey.toLowerCase(Locale.ROOT);
        return !lower.startsWith("your") && !lower.contains("placeholder");
    }

    private String buildUnavailableDiagnostics(String clamReason) {
        StringBuilder sb = new StringBuilder("Security scan could not be completed. This file has not been verified as safe.");
        if (host.isBlank()) {
            sb.append(" No ClamAV host configured (set CLAMAV_HOST)");
        } else {
            sb.append(" ClamAV unreachable at ").append(host).append(":").append(port);
            if (clamReason != null && !clamReason.isBlank()) {
                sb.append(" (").append(clamReason).append(")");
            }
        }
        if (!isCloudmersiveConfigured() && !"CLAMAV".equals(provider)) {
            sb.append(" and CLOUDMERSIVE_API_KEY is not configured.");
        } else {
            sb.append(".");
        }
        return sb.toString();
    }

    private String sendSimpleCommand(String command) throws IOException {
        try (Socket socket = openSocket()) {
            OutputStream out = socket.getOutputStream();
            out.write(command.getBytes(StandardCharsets.US_ASCII));
            out.flush();
            return readNullTerminatedReply(socket.getInputStream());
        }
    }

    private String streamBytesToClamd(byte[] content) throws IOException {
        try (Socket socket = openSocket()) {
            OutputStream out = socket.getOutputStream();
            out.write("zINSTREAM\0".getBytes(StandardCharsets.US_ASCII));

            int offset = 0;
            byte[] lenBuf = new byte[4];
            while (offset < content.length) {
                int len = Math.min(CHUNK_SIZE, content.length - offset);
                ByteBuffer.wrap(lenBuf).putInt(len);
                out.write(lenBuf);
                out.write(content, offset, len);
                offset += len;
            }
            out.write(new byte[]{0, 0, 0, 0});
            out.flush();

            return readNullTerminatedReply(socket.getInputStream());
        }
    }

    private Socket openSocket() throws IOException {
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), connectTimeoutMs);
        socket.setSoTimeout(readTimeoutMs);
        return socket;
    }

    private static String readNullTerminatedReply(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == 0) break;
            buffer.write(b);
            if (buffer.size() > 4096) break;
        }
        return buffer.toString(StandardCharsets.UTF_8).trim();
    }

    private AntivirusScanResult interpretClamdReply(String reply, String engineVersion) {
        if (reply == null || reply.isBlank()) {
            return new AntivirusScanResult(
                    AntivirusStatus.SCAN_FAILED, null, engineVersion,
                    "ClamAV returned an empty response. File rejected as SCAN_FAILED."
            );
        }

        String normalized = reply.trim();
        String lower = normalized.toLowerCase(Locale.ROOT);

        if (lower.startsWith("stream:") && lower.endsWith(" ok")) {
            return new AntivirusScanResult(
                    AntivirusStatus.CLEAN, null, engineVersion,
                    FileSecurityServiceImpl.MSG_CLEAN
            );
        }

        if (lower.startsWith("stream:") && lower.endsWith(" found")) {
            String threat = normalized.substring("stream:".length(), normalized.length() - "FOUND".length()).trim();
            if (threat.isBlank()) {
                threat = "Unknown.Malware.Signature";
            }
            return new AntivirusScanResult(
                    AntivirusStatus.MALICIOUS, threat, engineVersion,
                    "Known malware signature detected: " + threat
            );
        }

        return new AntivirusScanResult(
                AntivirusStatus.SCAN_FAILED, null, engineVersion,
                "Unexpected scanner outcome: " + normalized
        );
    }

    private static boolean parseSignaturesLoaded(String versionReply) {
        if (versionReply == null || versionReply.isBlank()) return false;
        String[] parts = versionReply.split("/");
        if (parts.length < 2) return false;
        try {
            return Integer.parseInt(parts[1].trim()) > 0;
        } catch (NumberFormatException ex) {
            return !parts[1].trim().isBlank();
        }
    }
}
