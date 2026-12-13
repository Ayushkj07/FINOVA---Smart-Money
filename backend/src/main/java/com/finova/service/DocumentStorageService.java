package com.finova.service;

import com.finova.entity.UploadedDocument;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface DocumentStorageService {
    UploadedDocument storeAndExtract(Long userId, MultipartFile file);
    List<UploadedDocument> getUserDocuments(Long userId);
    UploadedDocument getOwnedDocument(Long userId, Long documentId);
    byte[] downloadOwnedDocument(Long userId, Long documentId);
    void deleteOwnedDocument(Long userId, Long documentId);
}
