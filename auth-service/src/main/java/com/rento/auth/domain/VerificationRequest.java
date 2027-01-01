package com.rento.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "verification_requests")
public class VerificationRequest {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "user_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VerificationRequestStatus status = VerificationRequestStatus.PENDING;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "evidence_key", length = 512)
    private String evidenceKey;

    @Column(name = "reviewed_by", length = 36, columnDefinition = "CHAR(36)")
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected VerificationRequest() {
    }

    public VerificationRequest(String userId, String note, String evidenceKey) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.status = VerificationRequestStatus.PENDING;
        this.note = note;
        this.evidenceKey = evidenceKey;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public VerificationRequestStatus getStatus() {
        return status;
    }

    public String getNote() {
        return note;
    }

    public String getEvidenceKey() {
        return evidenceKey;
    }

    public String getReviewedBy() {
        return reviewedBy;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void decide(VerificationRequestStatus status, String reviewerId, String reason, Instant when) {
        this.status = status;
        this.reviewedBy = reviewerId;
        this.reason = reason;
        this.reviewedAt = when;
    }
}
