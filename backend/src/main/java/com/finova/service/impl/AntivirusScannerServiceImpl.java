package com.finova.service.impl;

import com.finova.dto.protection.SecurityScanDtos.AntivirusStatus;
import com.finova.dto.protection.SecurityScanDtos.ScannerHealthStatusDto;
import com.finova.service.AntivirusScannerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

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
 * Communicates directly with an isolated ClamAV daemon (clamd) over TCP using
 * the official zPING, zVERSION, and zINSTREAM commands. Never treats an
 * unavailable daemon, malformed protocol response, or scan failure as CLEAN.
 */
@Service
public class AntivirusScannerServiceImpl implements AntivirusScannerService {

    private static final Logger log = LoggerFactory.getLogger(AntivirusScannerServiceImpl.class);
    private static final int CHUNK_SIZE = 8192;

    private final boolean enabled;
    private final String host;
    private final int port;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;

    @Autowired
    public AntivirusScannerServiceImpl(
            @Value("${app.security.scanner.enabled:true}") boolean enabled,
            @Value("${app.security.scanner.host:localhost}") String host,
            @Value("${app.security.scanner.port:3310}") int port,
            @Value("${app.security.scanner.connect-timeout-ms:5000}") int connectTimeoutMs,
            @Value("${app.security.scanner.read-timeout-ms:15000}") int readTimeoutMs
    ) {
        this.enabled = enabled;
        this.host = host != null ? host.trim() : "";
        this.port = port;
        this.connectTimeoutMs = Math.max(500, connectTimeoutMs);
        this.readTimeoutMs = Math.max(1000, readTimeoutMs);
    }

    @Override
    public ScannerHealthStatusDto checkHealth() {
        if (!enabled || host.isBlank()) {
            return new ScannerHealthStatusDto(
                    enabled,
                    false,
                    false,
                    "Unavailable",
                    host,
                    port,
                    "ClamAV scanner is disabled or host is not configured."
            );
        }

        try {
            String pingReply = sendSimpleCommand("zPING\0");
            boolean pongOk = "PONG".equalsIgnoreCase(pingReply);
            if (!pongOk) {
                return new ScannerHealthStatusDto(
                        true,
                        false,
                        false,
                        "Unexpected reply",
                        host,
                        port,
                        "ClamAV daemon responded unexpectedly to PING."
                );
            }

            String versionReply = sendSimpleCommand("zVERSION\0");
            boolean signaturesLoaded = parseSignaturesLoaded(versionReply);
            String msg = signaturesLoaded
                    ? "ClamAV daemon reachable with loaded malware signatures."
                    : "ClamAV daemon responded, but signature database version could not be verified.";
            return new ScannerHealthStatusDto(
                    true,
                    true,
                    signaturesLoaded,
                    versionReply.isBlank() ? "ClamAV" : versionReply,
                    host,
                    port,
                    msg
            );
        } catch (IOException ex) {
            log.warn("ClamAV health check failed for {}:{}: {}", host, port, ex.getMessage());
            return new ScannerHealthStatusDto(
                    true,
                    false,
                    false,
                    "Unreachable",
                    host,
                    port,
                    "ClamAV daemon could not be reached. Uploads cannot be verified until scanner is online."
            );
        }
    }

    @Override
    public AntivirusScanResult scanBytes(byte[] content) {
        if (content == null || content.length == 0) {
            return new AntivirusScanResult(
                    AntivirusStatus.SCAN_FAILED,
                    null,
                    "ClamAV",
                    "Empty content cannot be scanned."
            );
        }
        if (!enabled || host.isBlank()) {
            return new AntivirusScanResult(
                    AntivirusStatus.SCAN_FAILED,
                    null,
                    "ClamAV (Disabled)",
                    "Antivirus scanner is disabled or unconfigured. Security scan could not be completed."
            );
        }

        String engineVersion = "ClamAV";
        try {
            // Verify signature database version if available
            try {
                String v = sendSimpleCommand("zVERSION\0");
                if (!v.isBlank()) {
                    engineVersion = v;
                }
            } catch (IOException ignored) {
                // Proceed to zINSTREAM so real connection failures still surface cleanly below
            }

            String scanReply = streamBytesToClamd(content);
            return interpretClamdReply(scanReply, engineVersion);
        } catch (IOException ex) {
            log.warn("ClamAV scan failed ({}:{}): {}", host, port, ex.getMessage());
            return new AntivirusScanResult(
                    AntivirusStatus.SCAN_FAILED,
                    null,
                    engineVersion,
                    "Security scan could not be completed. The file has not been approved for processing."
            );
        }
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
            // Terminate INSTREAM with 4 zero bytes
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
                    AntivirusStatus.SCAN_FAILED,
                    null,
                    engineVersion,
                    "ClamAV returned an empty response. File was rejected as SCAN_FAILED."
            );
        }

        String normalized = reply.trim();
        String lower = normalized.toLowerCase(Locale.ROOT);

        if (lower.startsWith("stream:") && lower.endsWith(" ok")) {
            return new AntivirusScanResult(
                    AntivirusStatus.CLEAN,
                    null,
                    engineVersion,
                    "No known malware was detected by the security scanner. The file can proceed to content analysis."
            );
        }

        if (lower.startsWith("stream:") && lower.endsWith(" found")) {
            String threat = normalized.substring("stream:".length(), normalized.length() - "FOUND".length()).trim();
            if (threat.isBlank()) {
                threat = "Unknown.Malware.Signature";
            }
            return new AntivirusScanResult(
                    AntivirusStatus.MALICIOUS,
                    threat,
                    engineVersion,
                    "Known malware signature detected: " + threat
            );
        }

        return new AntivirusScanResult(
                AntivirusStatus.SCAN_FAILED,
                null,
                engineVersion,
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
