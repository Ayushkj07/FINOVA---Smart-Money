package com.finova.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "link_verification_history", indexes = {
    @Index(name = "idx_lvh_res_checked", columnList = "resource_id, checked_at")
})
public class LinkVerificationHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resource_id", nullable = false)
    private LearningResource resource;

    @Column(name = "checked_url", nullable = false, length = 700)
    private String checkedUrl;

    @Column(name = "resolved_url", length = 700)
    private String resolvedUrl;

    @Column(name = "verification_status", nullable = false, length = 30)
    private String verificationStatus;

    @Column(name = "http_status_code")
    private Integer httpStatusCode;

    @Column(name = "title_detected", length = 255)
    private String titleDetected;

    @Column(length = 500)
    private String message;

    @Column(name = "checked_at", updatable = false)
    private Instant checkedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LearningResource getResource() { return resource; }
    public void setResource(LearningResource resource) { this.resource = resource; }
    public String getCheckedUrl() { return checkedUrl; }
    public void setCheckedUrl(String checkedUrl) { this.checkedUrl = checkedUrl; }
    public String getResolvedUrl() { return resolvedUrl; }
    public void setResolvedUrl(String resolvedUrl) { this.resolvedUrl = resolvedUrl; }
    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }
    public Integer getHttpStatusCode() { return httpStatusCode; }
    public void setHttpStatusCode(Integer httpStatusCode) { this.httpStatusCode = httpStatusCode; }
    public String getTitleDetected() { return titleDetected; }
    public void setTitleDetected(String titleDetected) { this.titleDetected = titleDetected; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Instant getCheckedAt() { return checkedAt; }
    public void setCheckedAt(Instant checkedAt) { this.checkedAt = checkedAt; }
}
