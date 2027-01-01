package com.rento.core.rental.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "usage_records")
public class UsageRecord {
    @Id @Column(length = 36, columnDefinition = "CHAR(36)") private String id;
    @Column(name = "booking_id", nullable = false, length = 36, columnDefinition = "CHAR(36)") private String bookingId;
    @Column(nullable = false, length = 16) private String kind;
    @Column(nullable = false, length = 20) private String unit;
    @Column(nullable = false, precision = 14, scale = 3) private BigDecimal reading;
    @Column(name = "observed_at", nullable = false) private Instant observedAt;
    @Column(name = "submitted_by", nullable = false, length = 36, columnDefinition = "CHAR(36)") private String submittedBy;
    @Column(nullable = false, length = 20) private String state = "SUBMITTED";
    @Column(name = "accepted_by", length = 36, columnDefinition = "CHAR(36)") private String acceptedBy;
    @Column(name = "supersedes_id", length = 36, columnDefinition = "CHAR(36)") private String supersedesId;
    @Column(name = "evidence_key", length = 512) private String evidenceKey;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private Long version;

    protected UsageRecord() {}
    public UsageRecord(String bookingId, String kind, String unit, BigDecimal reading, Instant observedAt, String submittedBy) {
        this.id = UUID.randomUUID().toString();
        this.bookingId = bookingId;
        this.kind = kind;
        this.unit = unit;
        this.reading = reading;
        this.observedAt = observedAt;
        this.submittedBy = submittedBy;
        this.state = "SUBMITTED";
    }

    @PrePersist void onCreate() { Instant n = Instant.now(); createdAt = n; updatedAt = n; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public String getKind() { return kind; }
    public String getUnit() { return unit; }
    public BigDecimal getReading() { return reading; }
    public String getSubmittedBy() { return submittedBy; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public void setAcceptedBy(String acceptedBy) { this.acceptedBy = acceptedBy; }
}
