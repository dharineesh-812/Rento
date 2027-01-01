package com.rento.core.rental.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "handovers")
public class Handover {
    @Id @Column(length = 36, columnDefinition = "CHAR(36)") private String id;
    @Column(name = "booking_id", nullable = false, unique = true, length = 36, columnDefinition = "CHAR(36)") private String bookingId;
    @Column(name = "condition_report", nullable = false, columnDefinition = "JSON") private String conditionReport;
    @Column(name = "owner_ack_at") private Instant ownerAckAt;
    @Column(name = "renter_ack_at") private Instant renterAckAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private Long version;

    protected Handover() {}
    public Handover(String bookingId, String conditionReport, Instant ownerAckAt) {
        this.id = UUID.randomUUID().toString();
        this.bookingId = bookingId;
        this.conditionReport = conditionReport;
        this.ownerAckAt = ownerAckAt;
    }

    @PrePersist void onCreate() { Instant n = Instant.now(); createdAt = n; updatedAt = n; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public Instant getOwnerAckAt() { return ownerAckAt; }
    public Instant getRenterAckAt() { return renterAckAt; }
    public void setRenterAckAt(Instant t) { this.renterAckAt = t; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant t) { this.completedAt = t; }
    public Long getVersion() { return version; }
}
