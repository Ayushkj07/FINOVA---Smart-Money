package com.finova.service.impl;

import com.finova.service.QuarantineService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.util.EnumSet;
import java.util.Set;

/**
 * Isolates flagged (MALICIOUS / SUSPICIOUS) uploads outside public web/static directories
 * with restricted file permissions and non-executable extensions.
 */
@Service
public class QuarantineServiceImpl implements QuarantineService {

    private static final Logger log = LoggerFactory.getLogger(QuarantineServiceImpl.class);

    private final Path quarantineRoot;
    private final Path tempRoot;

    public QuarantineServiceImpl(
            @Value("${app.security.scanner.quarantine-dir:./quarantine}") String quarantineDir,
            @Value("${app.security.scanner.temp-dir:./scan-temp}") String tempDir
    ) {
        this.quarantineRoot = Paths.get(quarantineDir).toAbsolutePath().normalize();
        this.tempRoot = Paths.get(tempDir).toAbsolutePath().normalize();
    }

    @Override
    public Path stageTemporaryFile(String scanId, byte[] bytes) {
        try {
            Files.createDirectories(tempRoot);
            Path tempPath = tempRoot.resolve(scanId + ".staging.bin").normalize();
            if (!tempPath.startsWith(tempRoot)) {
                throw new SecurityException("Invalid temporary staging path.");
            }
            Files.write(tempPath, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            restrictPermissions(tempPath);
            return tempPath;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to stage temporary security scan file.", ex);
        }
    }

    @Override
    public void cleanupTemporaryFile(Path tempPath) {
        if (tempPath == null) return;
        try {
            Path normalized = tempPath.toAbsolutePath().normalize();
            if (normalized.startsWith(tempRoot)) {
                Files.deleteIfExists(normalized);
            }
        } catch (IOException ex) {
            log.debug("Could not delete temporary scan file {}: {}", tempPath.getFileName(), ex.getMessage());
        }
    }

    @Override
    public String quarantineFile(Long userId, String scanId, byte[] rawBytes, String classificationReason) {
        try {
            Path userQuarantineDir = quarantineRoot.resolve("user_" + userId).normalize();
            if (!userQuarantineDir.startsWith(quarantineRoot)) {
                throw new SecurityException("Invalid quarantine path resolution.");
            }
            Files.createDirectories(userQuarantineDir);

            // Non-executable .quarantine filename
            Path quarantineFile = userQuarantineDir.resolve(scanId + ".quarantine").normalize();
            if (!quarantineFile.startsWith(userQuarantineDir)) {
                throw new SecurityException("Invalid quarantine target path.");
            }
            Files.write(quarantineFile, rawBytes, StandardOpenOption.CREATE_NEW);
            restrictPermissions(quarantineFile);
            log.warn("Quarantined file scanId={} userId={} reason={}", scanId, userId, classificationReason);
            return quarantineFile.toString();
        } catch (IOException ex) {
            log.error("Failed to persist quarantined payload scanId={}: {}", scanId, ex.getMessage());
            return "quarantine-failed-to-write";
        }
    }

    private static void restrictPermissions(Path path) {
        try {
            Set<PosixFilePermission> perms = EnumSet.of(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE
            );
            Files.setPosixFilePermissions(path, perms);
        } catch (UnsupportedOperationException | IOException ignored) {
            // Non-POSIX filesystem (e.g., Windows NTFS); best-effort non-executable storage
        }
    }
}
