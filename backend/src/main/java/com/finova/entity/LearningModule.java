package com.finova.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "learning_modules", indexes = {
    @Index(name = "idx_lm_category", columnList = "category, display_order")
})
public class LearningModule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String slug;

    @Column(nullable = false, length = 50)
    private String category;

    @Column(nullable = false, length = 20)
    private String difficulty = "BEGINNER";

    @Column(name = "learning_path", length = 20)
    private String learningPath = "BEGINNER";

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "title_hi", length = 200)
    private String titleHi;

    @Column(name = "title_mr", length = 200)
    private String titleMr;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String summary;

    @Column(name = "content_en", nullable = false, columnDefinition = "TEXT")
    private String contentEn;

    @Column(name = "content_hi", columnDefinition = "TEXT")
    private String contentHi;

    @Column(name = "content_mr", columnDefinition = "TEXT")
    private String contentMr;

    @Column(name = "video_url", length = 500)
    private String videoUrl;

    @Column(name = "reading_source_name", length = 200)
    private String readingSourceName;

    @Column(name = "reading_source_url", length = 500)
    private String readingSourceUrl;

    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes = 10;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder = 1;

    @Column(name = "is_published", nullable = false)
    private Boolean isPublished = true;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getDifficulty() { return difficulty; }
    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }
    public String getLearningPath() { return learningPath; }
    public void setLearningPath(String learningPath) { this.learningPath = learningPath; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getTitleHi() { return titleHi; }
    public void setTitleHi(String titleHi) { this.titleHi = titleHi; }
    public String getTitleMr() { return titleMr; }
    public void setTitleMr(String titleMr) { this.titleMr = titleMr; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getContentEn() { return contentEn; }
    public void setContentEn(String contentEn) { this.contentEn = contentEn; }
    public String getContentHi() { return contentHi; }
    public void setContentHi(String contentHi) { this.contentHi = contentHi; }
    public String getContentMr() { return contentMr; }
    public void setContentMr(String contentMr) { this.contentMr = contentMr; }
    public String getVideoUrl() { return videoUrl; }
    public void setVideoUrl(String videoUrl) { this.videoUrl = videoUrl; }
    public String getReadingSourceName() { return readingSourceName; }
    public void setReadingSourceName(String readingSourceName) { this.readingSourceName = readingSourceName; }
    public String getReadingSourceUrl() { return readingSourceUrl; }
    public void setReadingSourceUrl(String readingSourceUrl) { this.readingSourceUrl = readingSourceUrl; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
    public Integer getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
    public Boolean getIsPublished() { return isPublished; }
    public void setIsPublished(Boolean isPublished) { this.isPublished = isPublished; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
