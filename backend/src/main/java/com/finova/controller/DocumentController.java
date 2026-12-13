package com.finova.controller;

import com.finova.entity.UploadedDocument;
import com.finova.security.UserPrincipal;
import com.finova.service.DocumentStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/documents")
@Tag(name = "Secure Documents", description = "Secure upload, OCR text extraction, owner-only retrieval, and deletion")
public class DocumentController {

    private final DocumentStorageService documentStorageService;

    public DocumentController(DocumentStorageService documentStorageService) {
        this.documentStorageService = documentStorageService;
    }

    public record DocumentSummaryDto(
            Long id,
            String originalFilename,
            String contentType,
            Long fileSize,
            String sha256Hash,
            String ocrMethod,
            String scanStatus,
            String extractedTextPreview,
            Instant createdAt
    ) {}

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload JPG, PNG, PDF, or TXT document securely with validation and text extraction")
    public ResponseEntity<DocumentSummaryDto> upload(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam("file") MultipartFile file) {
        UploadedDocument doc = documentStorageService.storeAndExtract(userPrincipal.getId(), file);
        return new ResponseEntity<>(toDto(doc), HttpStatus.CREATED);
    }

    @GetMapping
    @Operation(summary = "List user's securely uploaded documents")
    public ResponseEntity<List<DocumentSummaryDto>> list(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(documentStorageService.getUserDocuments(userPrincipal.getId())
                .stream().map(this::toDto).toList());
    }

    @GetMapping("/{id}/download")
    @Operation(summary = "Download an owned uploaded document")
    public ResponseEntity<byte[]> download(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        UploadedDocument doc = documentStorageService.getOwnedDocument(userPrincipal.getId(), id);
        byte[] bytes = documentStorageService.downloadOwnedDocument(userPrincipal.getId(), id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + doc.getOriginalFilename() + "\"")
                .contentType(MediaType.parseMediaType(doc.getContentType()))
                .body(bytes);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Securely delete an owned uploaded document")
    public ResponseEntity<Map<String, String>> delete(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        documentStorageService.deleteOwnedDocument(userPrincipal.getId(), id);
        return ResponseEntity.ok(Map.of("message", "Document securely deleted."));
    }

    private DocumentSummaryDto toDto(UploadedDocument doc) {
        String text = doc.getExtractedText() != null ? doc.getExtractedText() : "";
        String preview = text.length() > 600 ? text.substring(0, 600) + "..." : text;
        return new DocumentSummaryDto(
                doc.getId(),
                doc.getOriginalFilename(),
                doc.getContentType(),
                doc.getFileSize(),
                doc.getSha256Hash(),
                doc.getOcrMethod(),
                doc.getScanStatus(),
                preview,
                doc.getCreatedAt()
        );
    }
}
