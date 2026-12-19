package com.finova.service.impl;

import com.finova.dto.protection.SecurityScanDtos.AntivirusStatus;
import com.finova.entity.UploadedDocument;
import com.finova.entity.User;
import com.finova.exception.BadRequestException;
import com.finova.exception.ResourceNotFoundException;
import com.finova.repository.UploadedDocumentRepository;
import com.finova.repository.UserRepository;
import com.finova.service.AiGatewayService;
import com.finova.service.AntivirusScannerService;
import com.finova.service.DocumentStorageService;
import com.finova.service.ImageValidationService;
import com.finova.service.QuarantineService;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

@Service
public class DocumentStorageServiceImpl implements DocumentStorageService {

    private static final Logger log = LoggerFactory.getLogger(DocumentStorageServiceImpl.class);
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "pdf", "txt");

    private final UploadedDocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final AiGatewayService aiGatewayService;
    private final AntivirusScannerService antivirusScannerService;
    private final ImageValidationService imageValidationService;
    private final QuarantineService quarantineService;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @Value("${app.upload.max-file-bytes:5242880}")
    private long maxFileBytes;

    public DocumentStorageServiceImpl(UploadedDocumentRepository documentRepository,
                                      UserRepository userRepository,
                                      AiGatewayService aiGatewayService,
                                      AntivirusScannerService antivirusScannerService,
                                      ImageValidationService imageValidationService,
                                      QuarantineService quarantineService) {
        this.documentRepository = documentRepository;
        this.userRepository = userRepository;
        this.aiGatewayService = aiGatewayService;
        this.antivirusScannerService = antivirusScannerService;
        this.imageValidationService = imageValidationService;
        this.quarantineService = quarantineService;
    }

    @Override
    @Transactional
    public UploadedDocument storeAndExtract(Long userId, MultipartFile file) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a non-empty file (JPG, PNG, PDF, or TXT).");
        }
        if (file.getSize() > maxFileBytes) {
            throw new BadRequestException("File exceeds maximum allowed size of " + (maxFileBytes / (1024 * 1024)) + " MB.");
        }

        String originalName = sanitizeFilename(file.getOriginalFilename());
        String ext = extractExtension(originalName);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BadRequestException("Unsupported file format. Allowed formats: JPG, PNG, PDF, TXT.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Unable to read uploaded file bytes.");
        }

        String extractedText = "";
        String ocrMethod = "NONE";
        byte[] bytesToPersist = bytes;
        if ("txt".equals(ext)) {
            validateMagicBytesAndScreenContent(ext, bytes);
            extractedText = new String(bytes, StandardCharsets.UTF_8).trim();
            ocrMethod = "DIRECT_TXT";
        } else if ("pdf".equals(ext)) {
            validateMagicBytesAndScreenContent(ext, bytes);
            extractedText = extractPdfText(bytes);
            ocrMethod = extractedText.isBlank() ? "PDF_NO_EMBEDDED_TEXT" : "OPENPDF_TEXT_EXTRACTOR";
        } else {
            // Mandatory antivirus scan BEFORE decoding or sending images to Gemini Vision OCR
            AntivirusScannerService.AntivirusScanResult avResult = antivirusScannerService.scanBytes(bytes);
            if (avResult.status() == AntivirusStatus.MALICIOUS) {
                quarantineService.quarantineFile(userId, UUID.randomUUID().toString(), bytes, "AV_THREAT:" + avResult.detectedThreat());
                throw new BadRequestException(FileSecurityServiceImpl.MSG_MALICIOUS);
            }
            if (avResult.status() == AntivirusStatus.SCAN_FAILED) {
                throw new BadRequestException(FileSecurityServiceImpl.MSG_SCAN_FAILED);
            }
            ImageValidationService.ImageValidationOutcome imgCheck =
                    imageValidationService.validateAndSanitize(originalName, file.getContentType(), bytes);
            if (!imgCheck.passed()) {
                quarantineService.quarantineFile(userId, UUID.randomUUID().toString(), bytes, "IMG_ANOMALY:" + imgCheck.failureReason());
                throw new BadRequestException(imgCheck.failureReason());
            }
            bytesToPersist = imgCheck.sanitizedBytes();
            Optional<String> visionText = aiGatewayService.extractTextFromImage(userId, bytesToPersist, imgCheck.sanitizedMimeType());
            if (visionText.isPresent()) {
                extractedText = visionText.get();
                ocrMethod = "GEMINI_VISION_OCR";
            } else {
                ocrMethod = aiGatewayService.isGeminiConfigured()
                        ? "IMAGE_OCR_EMPTY"
                        : "IMAGE_OCR_API_UNCONFIGURED";
            }
        }

        String canonicalContentType = ("txt".equals(ext) || "pdf".equals(ext)) ? canonicalMimeType(ext) : "image/png";
        String sha256 = computeSha256(bytesToPersist);
        String storedFilename = UUID.randomUUID() + "." + ("txt".equals(ext) || "pdf".equals(ext) ? ext : "png");
        Path userDir = Paths.get(uploadDir).toAbsolutePath().normalize().resolve("user_" + userId);
        Path destination = userDir.resolve(storedFilename).normalize();
        if (!destination.startsWith(userDir)) {
            throw new BadRequestException("Invalid storage path resolution.");
        }

        try {
            Files.createDirectories(userDir);
            Files.write(destination, bytesToPersist, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            log.error("Failed to store uploaded file safely for user {}: {}", userId, e.getMessage());
            throw new BadRequestException("Failed to persist uploaded document securely.");
        }

        UploadedDocument doc = new UploadedDocument();
        doc.setUser(user);
        doc.setOriginalFilename(originalName);
        doc.setStoredFilename(storedFilename);
        doc.setContentType(canonicalContentType);
        doc.setFileSize((long) bytesToPersist.length);
        doc.setSha256Hash(sha256);
        doc.setExtractedText(extractedText);
        doc.setOcrMethod(ocrMethod);
        doc.setScanStatus("CLEAN");
        doc.setStoragePath(destination.toString());
        doc.setIsDeleted(false);

        return documentRepository.save(doc);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UploadedDocument> getUserDocuments(Long userId) {
        return documentRepository.findByUserIdAndIsDeletedFalseOrderByCreatedAtDesc(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public UploadedDocument getOwnedDocument(Long userId, Long documentId) {
        return documentRepository.findByIdAndUserIdAndIsDeletedFalse(documentId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found or access denied."));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadOwnedDocument(Long userId, Long documentId) {
        UploadedDocument doc = getOwnedDocument(userId, documentId);
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path filePath = Paths.get(doc.getStoragePath()).toAbsolutePath().normalize();
        if (!filePath.startsWith(root) || !Files.exists(filePath)) {
            throw new ResourceNotFoundException("Stored document file is unavailable.");
        }
        try {
            return Files.readAllBytes(filePath);
        } catch (IOException e) {
            throw new BadRequestException("Unable to read stored document.");
        }
    }

    @Override
    @Transactional
    public void deleteOwnedDocument(Long userId, Long documentId) {
        UploadedDocument doc = getOwnedDocument(userId, documentId);
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path filePath = Paths.get(doc.getStoragePath()).toAbsolutePath().normalize();
        try {
            if (filePath.startsWith(root)) {
                Files.deleteIfExists(filePath);
            }
        } catch (IOException e) {
            log.warn("Could not delete file on disk for doc {}: {}", documentId, e.getMessage());
        }
        doc.setIsDeleted(true);
        doc.setExtractedText(null);
        documentRepository.save(doc);
    }

    private void validateMagicBytesAndScreenContent(String ext, byte[] bytes) {
        if (bytes.length < 4 && !"txt".equals(ext)) {
            throw new BadRequestException("File appears corrupted or truncated.");
        }
        // Reject Windows PE / Linux ELF executables regardless of extension
        if (bytes.length >= 2 && bytes[0] == 'M' && bytes[1] == 'Z') {
            throw new BadRequestException("Executable payloads are blocked by security screening.");
        }
        if (bytes.length >= 4 && bytes[0] == 0x7F && bytes[1] == 'E' && bytes[2] == 'L' && bytes[3] == 'F') {
            throw new BadRequestException("Executable payloads are blocked by security screening.");
        }

        switch (ext) {
            case "jpg", "jpeg" -> {
                if ((bytes[0] & 0xFF) != 0xFF || (bytes[1] & 0xFF) != 0xD8 || (bytes[2] & 0xFF) != 0xFF) {
                    throw new BadRequestException("Invalid JPEG file signature.");
                }
                verifyReadableImage(bytes);
            }
            case "png" -> {
                if ((bytes[0] & 0xFF) != 0x89 || bytes[1] != 'P' || bytes[2] != 'N' || bytes[3] != 'G') {
                    throw new BadRequestException("Invalid PNG file signature.");
                }
                verifyReadableImage(bytes);
            }
            case "pdf" -> {
                if (bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D' || bytes[3] != 'F') {
                    throw new BadRequestException("Invalid PDF file signature.");
                }
                String asciiHead = new String(bytes, 0, Math.min(bytes.length, 65536), StandardCharsets.ISO_8859_1);
                if (asciiHead.contains("/JavaScript") || asciiHead.contains("/JS") || asciiHead.contains("/Launch")) {
                    throw new BadRequestException("PDF rejected by security screening because it contains active script or launch actions.");
                }
            }
            case "txt" -> {
                for (byte b : bytes) {
                    if (b == 0) {
                        throw new BadRequestException("Binary data is not permitted in TXT files.");
                    }
                }
                String lower = new String(bytes, StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
                if (lower.contains("<script") || lower.contains("javascript:")) {
                    throw new BadRequestException("Potentially unsafe script tags detected in text file.");
                }
            }
            default -> throw new BadRequestException("Unsupported file type.");
        }
    }

    private void verifyReadableImage(byte[] bytes) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) {
                throw new BadRequestException("Uploaded image cannot be decoded safely.");
            }
        } catch (IOException e) {
            throw new BadRequestException("Uploaded image failed integrity verification.");
        }
    }

    private String extractPdfText(byte[] bytes) {
        try {
            PdfReader reader = new PdfReader(bytes);
            try {
                PdfTextExtractor extractor = new PdfTextExtractor(reader);
                StringBuilder sb = new StringBuilder();
                int pages = Math.min(reader.getNumberOfPages(), 15);
                for (int p = 1; p <= pages; p++) {
                    String pageText = extractor.getTextFromPage(p);
                    if (pageText != null && !pageText.isBlank()) {
                        sb.append(pageText.trim()).append("\n");
                    }
                }
                return sb.toString().trim();
            } finally {
                reader.close();
            }
        } catch (Exception ex) {
            log.warn("PDF text extraction failed: {}", ex.getMessage());
            return "";
        }
    }

    private String sanitizeFilename(String original) {
        if (original == null || original.isBlank()) {
            return "document.txt";
        }
        String base = Paths.get(original).getFileName().toString();
        return base.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private String extractExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx == filename.length() - 1) return "";
        return filename.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    private String canonicalMimeType(String ext) {
        return switch (ext) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            case "pdf" -> "application/pdf";
            default -> "text/plain";
        };
    }

    private String computeSha256(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "unavailable";
        }
    }
}
