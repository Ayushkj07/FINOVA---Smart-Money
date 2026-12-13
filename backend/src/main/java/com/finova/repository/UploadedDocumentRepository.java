package com.finova.repository;

import com.finova.entity.UploadedDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface UploadedDocumentRepository extends JpaRepository<UploadedDocument, Long> {
    List<UploadedDocument> findByUserIdAndIsDeletedFalseOrderByCreatedAtDesc(Long userId);
    Optional<UploadedDocument> findByIdAndUserIdAndIsDeletedFalse(Long id, Long userId);
}
