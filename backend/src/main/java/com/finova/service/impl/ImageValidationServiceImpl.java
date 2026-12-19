package com.finova.service.impl;

import com.finova.dto.protection.SecurityScanDtos.StructuralCheckSummaryDto;
import com.finova.service.ImageValidationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.*;
import java.util.List;

/**
 * Performs deep file signature, MIME matching, structural ImageIO decoding (JPG/PNG/WEBP),
 * embedded polyglot/script screening, dimension bounds checks, and clean re-encoding.
 */
@Service
public class ImageValidationServiceImpl implements ImageValidationService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final String EICAR_SIGNATURE = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";

    @Value("${app.security.scanner.max-image-bytes:5242880}")
    private long maxImageBytes = 5242880L;

    @Value("${app.security.scanner.max-image-width:6000}")
    private int maxWidth = 6000;

    @Value("${app.security.scanner.max-image-height:6000}")
    private int maxHeight = 6000;

    @Value("${app.security.scanner.max-image-pixels:24000000}")
    private long maxPixels = 24000000L;

    @Override
    public boolean isAllowedImageExtension(String extension) {
        return extension != null && ALLOWED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT));
    }

    @Override
    public ImageValidationOutcome validateAndSanitize(
            String originalFilename,
            String declaredMimeType,
            byte[] rawBytes
    ) {
        List<String> anomalyFlags = new ArrayList<>();
        String ext = extractExtension(originalFilename);
        String declaredMime = declaredMimeType != null ? declaredMimeType.trim().toLowerCase(Locale.ROOT) : "";

        if (rawBytes == null || rawBytes.length < 12) {
            anomalyFlags.add("TRUNCATED_OR_EMPTY_IMAGE");
            return suspiciousOutcome("File is empty or too small to be a valid image.",
                    ext, declaredMime, false, false, false, null, null, anomalyFlags);
        }

        if (rawBytes.length > maxImageBytes) {
            anomalyFlags.add("IMAGE_SIZE_LIMIT_EXCEEDED");
            return suspiciousOutcome("Image exceeds maximum permitted size (" + (maxImageBytes / (1024 * 1024)) + " MB).",
                    ext, declaredMime, false, false, false, null, null, anomalyFlags);
        }

        // Screen binary payload signatures & polyglot markers
        if (containsExecutableHeader(rawBytes)) {
            anomalyFlags.add("EXECUTABLE_BINARY_HEADER_DETECTED");
        }
        String suspiciousToken = scanEmbeddedPayloads(rawBytes);
        if (suspiciousToken != null) {
            anomalyFlags.add("SUSPICIOUS_EMBEDDED_PAYLOAD:" + suspiciousToken);
        }

        String detectedFormat = detectActualImageFormat(rawBytes);
        boolean magicValid = detectedFormat != null;
        if (!magicValid) {
            anomalyFlags.add("INVALID_MAGIC_BYTES");
        }

        String expectedFormat = expectedFormatFromExtension(ext);
        boolean mimeMatched = isDeclaredMimeCompatible(declaredMime, expectedFormat)
                && (detectedFormat == null || detectedFormat.equals(expectedFormat));
        if (!mimeMatched) {
            anomalyFlags.add("MIME_OR_EXTENSION_MISMATCH");
        }

        if (!anomalyFlags.isEmpty()) {
            return suspiciousOutcome(
                    "Structural security check flagged unusual characteristics (" + String.join(", ", anomalyFlags) + ").",
                    detectedFormat != null ? detectedFormat : ext,
                    declaredMime,
                    mimeMatched,
                    magicValid,
                    false,
                    null,
                    null,
                    anomalyFlags
            );
        }

        // Inspect dimensions BEFORE full pixel decode to prevent decompression bombs
        int[] dims;
        try {
            dims = readDimensionsSafely(rawBytes, detectedFormat);
        } catch (IOException ex) {
            anomalyFlags.add("CORRUPTED_IMAGE_HEADER");
            return suspiciousOutcome("Malformed or corrupted image metadata.",
                    detectedFormat, declaredMime, true, true, false, null, null, anomalyFlags);
        }

        if (dims == null || dims[0] <= 0 || dims[1] <= 0) {
            anomalyFlags.add("INVALID_IMAGE_DIMENSIONS");
            return suspiciousOutcome("Image dimensions are invalid or unreadable.",
                    detectedFormat, declaredMime, true, true, false, null, null, anomalyFlags);
        }

        long pixelCount = (long) dims[0] * dims[1];
        if (dims[0] > maxWidth || dims[1] > maxHeight || pixelCount > maxPixels) {
            anomalyFlags.add("IMAGE_DIMENSIONS_EXCEEDED");
            return suspiciousOutcome("Image dimensions (" + dims[0] + "x" + dims[1] + ") exceed allowed bounds.",
                    detectedFormat, declaredMime, true, true, false, dims[0], dims[1], anomalyFlags);
        }

        // Check trailing payload after PNG IEND / JPEG EOI
        if (hasSuspiciousTrailingData(rawBytes, detectedFormat)) {
            anomalyFlags.add("SUSPICIOUS_TRAILING_DATA_AFTER_EOF");
            return suspiciousOutcome("Unexpected trailing data detected past image end marker.",
                    detectedFormat, declaredMime, true, true, false, dims[0], dims[1], anomalyFlags);
        }

        // Decode pixel raster & re-encode clean sanitized bytes
        try {
            if ("WEBP".equals(detectedFormat)) {
                byte[] sanitizedWebp = stripUnsafeWebpMetadataChunks(rawBytes);
                StructuralCheckSummaryDto summary = new StructuralCheckSummaryDto(
                        detectedFormat,
                        declaredMime,
                        true,
                        true,
                        true,
                        true,
                        dims[0],
                        dims[1],
                        List.of()
                );
                return new ImageValidationOutcome(
                        true,
                        false,
                        null,
                        canonicalMimeFromFormat(detectedFormat),
                        detectedFormat,
                        sanitizedWebp,
                        "image/webp",
                        summary
                );
            }

            BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(rawBytes));
            if (decoded == null || decoded.getWidth() <= 0 || decoded.getHeight() <= 0) {
                anomalyFlags.add("IMAGE_PIXEL_DECODE_FAILED");
                return suspiciousOutcome("Image pixel stream is corrupted or cannot be safely decoded.",
                        detectedFormat, declaredMime, true, true, false, dims[0], dims[1], anomalyFlags);
            }

            byte[] sanitizedPng = reencodeCleanPng(decoded);
            StructuralCheckSummaryDto summary = new StructuralCheckSummaryDto(
                    detectedFormat,
                    declaredMime,
                    true,
                    true,
                    true,
                    true,
                    decoded.getWidth(),
                    decoded.getHeight(),
                    List.of()
            );

            return new ImageValidationOutcome(
                    true,
                    false,
                    null,
                    canonicalMimeFromFormat(detectedFormat),
                    detectedFormat,
                    sanitizedPng,
                    "image/png",
                    summary
            );
        } catch (Exception ex) {
            anomalyFlags.add("IMAGE_DECODE_EXCEPTION");
            return suspiciousOutcome("Corrupted or malformed image payload failed safe pixel decoding.",
                    detectedFormat, declaredMime, true, true, false, dims[0], dims[1], anomalyFlags);
        }
    }

    private int[] readDimensionsSafely(byte[] bytes, String expectedFormat) throws IOException {
        if ("WEBP".equals(expectedFormat)) {
            return parseWebpDimensionsSafely(bytes);
        }
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (iis == null) return null;
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, true, true);
                String formatName = reader.getFormatName() != null
                        ? reader.getFormatName().toUpperCase(Locale.ROOT)
                        : "";
                if (!expectedFormat.equals(normalizeFormatName(formatName))) {
                    return null;
                }
                return new int[]{reader.getWidth(0), reader.getHeight(0)};
            } finally {
                reader.dispose();
            }
        }
    }

    private static int[] parseWebpDimensionsSafely(byte[] b) {
        if (b.length < 28) return null;
        long declaredRiffSize = Integer.toUnsignedLong(readLittleEndianInt(b, 4));
        if (declaredRiffSize + 8 != b.length) {
            return null;
        }
        int offset = 12;
        while (offset + 8 <= b.length) {
            String fourCc = new String(b, offset, 4, StandardCharsets.US_ASCII);
            long chunkSize = Integer.toUnsignedLong(readLittleEndianInt(b, offset + 4));
            int payloadStart = offset + 8;
            long paddedSize = chunkSize + (chunkSize % 2);
            if (chunkSize == 0 || payloadStart + chunkSize > b.length) {
                return null;
            }
            if ("VP8 ".equals(fourCc) && chunkSize >= 10) {
                // Keyframe starts with 3-byte frame tag + 0x9D 0x01 0x2A sync bytes
                if ((b[payloadStart + 3] & 0xFF) == 0x9D
                        && (b[payloadStart + 4] & 0xFF) == 0x01
                        && (b[payloadStart + 5] & 0xFF) == 0x2A) {
                    int w = ((b[payloadStart + 6] & 0xFF) | ((b[payloadStart + 7] & 0xFF) << 8)) & 0x3FFF;
                    int h = ((b[payloadStart + 8] & 0xFF) | ((b[payloadStart + 9] & 0xFF) << 8)) & 0x3FFF;
                    return new int[]{w, h};
                }
                return null;
            } else if ("VP8L".equals(fourCc) && chunkSize >= 5) {
                if ((b[payloadStart] & 0xFF) != 0x2F) return null;
                long bits = Integer.toUnsignedLong(readLittleEndianInt(b, payloadStart + 1));
                int w = (int) (bits & 0x3FFF) + 1;
                int h = (int) ((bits >> 14) & 0x3FFF) + 1;
                return new int[]{w, h};
            } else if ("VP8X".equals(fourCc) && chunkSize >= 10) {
                int w = ((b[payloadStart + 4] & 0xFF) | ((b[payloadStart + 5] & 0xFF) << 8) | ((b[payloadStart + 6] & 0xFF) << 16)) + 1;
                int h = ((b[payloadStart + 7] & 0xFF) | ((b[payloadStart + 8] & 0xFF) << 8) | ((b[payloadStart + 9] & 0xFF) << 16)) + 1;
                return new int[]{w, h};
            }
            offset = (int) (payloadStart + paddedSize);
        }
        return null;
    }

    private static byte[] stripUnsafeWebpMetadataChunks(byte[] b) throws IOException {
        ByteArrayOutputStream chunks = new ByteArrayOutputStream();
        int offset = 12;
        while (offset + 8 <= b.length) {
            String fourCc = new String(b, offset, 4, StandardCharsets.US_ASCII);
            int chunkSize = readLittleEndianInt(b, offset + 4);
            int totalChunk = 8 + chunkSize + (chunkSize % 2);
            if (chunkSize <= 0 || offset + totalChunk > b.length) {
                throw new IOException("Corrupt WebP chunk boundary.");
            }
            // Strip EXIF and XMP metadata chunks to prevent metadata/script hiding
            if (!"EXIF".equals(fourCc) && !"XMP ".equals(fourCc)) {
                chunks.write(b, offset, totalChunk);
            }
            offset += totalChunk;
        }
        byte[] chunkBytes = chunks.toByteArray();
        ByteArrayOutputStream out = new ByteArrayOutputStream(12 + chunkBytes.length);
        out.write("RIFF".getBytes(StandardCharsets.US_ASCII));
        int newRiffSize = 4 + chunkBytes.length;
        out.write(newRiffSize & 0xFF);
        out.write((newRiffSize >> 8) & 0xFF);
        out.write((newRiffSize >> 16) & 0xFF);
        out.write((newRiffSize >> 24) & 0xFF);
        out.write("WEBP".getBytes(StandardCharsets.US_ASCII));
        out.write(chunkBytes);
        return out.toByteArray();
    }

    private static int readLittleEndianInt(byte[] b, int offset) {
        return (b[offset] & 0xFF)
                | ((b[offset + 1] & 0xFF) << 8)
                | ((b[offset + 2] & 0xFF) << 16)
                | ((b[offset + 3] & 0xFF) << 24);
    }

    private static byte[] reencodeCleanPng(BufferedImage source) throws IOException {
        int type = source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage clean = new BufferedImage(source.getWidth(), source.getHeight(), type);
        Graphics2D g = clean.createGraphics();
        try {
            if (type == BufferedImage.TYPE_INT_RGB) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, clean.getWidth(), clean.getHeight());
            }
            g.drawImage(source, 0, 0, null);
        } finally {
            g.dispose();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(clean, "png", out)) {
            throw new IOException("Failed to re-encode clean PNG.");
        }
        return out.toByteArray();
    }

    private static String detectActualImageFormat(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "JPEG";
        }
        if (b.length >= 8
                && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return "PNG";
        }
        if (b.length >= 12
                && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "WEBP";
        }
        return null;
    }

    private static boolean containsExecutableHeader(byte[] b) {
        if (b.length >= 2 && b[0] == 'M' && b[1] == 'Z') return true; // Windows PE
        if (b.length >= 4 && b[0] == 0x7F && b[1] == 'E' && b[2] == 'L' && b[3] == 'F') return true; // ELF
        if (b.length >= 2 && b[0] == '#' && b[1] == '!') return true; // Shell script shebang
        return false;
    }

    private static String scanEmbeddedPayloads(byte[] b) {
        String ascii = new String(b, StandardCharsets.ISO_8859_1);
        if (ascii.contains(EICAR_SIGNATURE)) {
            return "EICAR_SIGNATURE";
        }
        String lower = ascii.toLowerCase(Locale.ROOT);
        for (String marker : List.of("<script", "</script", "<?php", "javascript:", "<svg", "/javascript", "/launch")) {
            if (lower.contains(marker)) {
                return marker.replace("<", "").replace("/", "").toUpperCase(Locale.ROOT);
            }
        }
        return null;
    }

    private static boolean hasSuspiciousTrailingData(byte[] b, String format) {
        if ("PNG".equals(format)) {
            // PNG ends with IEND chunk: 49 45 4E 44 AE 42 60 82
            byte[] iend = new byte[]{0x49, 0x45, 0x4E, 0x44, (byte) 0xAE, 0x42, 0x60, (byte) 0x82};
            int idx = indexOfLast(b, iend);
            if (idx < 0) return true; // Missing IEND = truncated/malformed PNG
            int trailing = b.length - (idx + iend.length);
            return trailing > 128;
        }
        if ("JPEG".equals(format)) {
            // Valid JPEGs normally end with EOI 0xFF 0xD9 (possibly tiny trailing padding)
            byte[] eoi = new byte[]{(byte) 0xFF, (byte) 0xD9};
            int idx = indexOfLast(b, eoi);
            if (idx < 0) return true;
            int trailing = b.length - (idx + eoi.length);
            return trailing > 256;
        }
        return false;
    }

    private static int indexOfLast(byte[] haystack, byte[] needle) {
        for (int i = haystack.length - needle.length; i >= 0; i--) {
            boolean match = true;
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) {
                    match = false;
                    break;
                }
            }
            if (match) return i;
        }
        return -1;
    }

    private static String extractExtension(String filename) {
        if (filename == null || filename.isBlank()) return "";
        String base = Paths.get(filename).getFileName().toString();
        int idx = base.lastIndexOf('.');
        if (idx < 0 || idx == base.length() - 1) return "";
        return base.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    private static String expectedFormatFromExtension(String ext) {
        return switch (ext) {
            case "jpg", "jpeg" -> "JPEG";
            case "png" -> "PNG";
            case "webp" -> "WEBP";
            default -> "";
        };
    }

    private static String normalizeFormatName(String format) {
        if ("JPG".equals(format) || "JPEG".equals(format)) return "JPEG";
        if ("PNG".equals(format)) return "PNG";
        if ("WEBP".equals(format)) return "WEBP";
        return format;
    }

    private static String canonicalMimeFromFormat(String format) {
        return switch (format) {
            case "JPEG" -> "image/jpeg";
            case "PNG" -> "image/png";
            case "WEBP" -> "image/webp";
            default -> "application/octet-stream";
        };
    }

    private static boolean isDeclaredMimeCompatible(String declaredMime, String expectedFormat) {
        if (declaredMime == null || declaredMime.isBlank() || "application/octet-stream".equals(declaredMime)) {
            return !expectedFormat.isBlank();
        }
        return switch (expectedFormat) {
            case "JPEG" -> "image/jpeg".equals(declaredMime) || "image/jpg".equals(declaredMime) || "image/pjpeg".equals(declaredMime);
            case "PNG" -> "image/png".equals(declaredMime);
            case "WEBP" -> "image/webp".equals(declaredMime);
            default -> false;
        };
    }

    private static ImageValidationOutcome suspiciousOutcome(
            String reason,
            String format,
            String declaredMime,
            boolean mimeMatched,
            boolean magicValid,
            boolean decoded,
            Integer width,
            Integer height,
            List<String> flags
    ) {
        return new ImageValidationOutcome(
                false,
                true,
                reason,
                canonicalMimeFromFormat(format),
                format,
                null,
                null,
                new StructuralCheckSummaryDto(format, declaredMime, mimeMatched, magicValid, decoded, false, width, height, flags)
        );
    }
}
