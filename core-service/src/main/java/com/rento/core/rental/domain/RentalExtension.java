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
@Table(name = "rental_extensions")
public class RentalExtension {
    @Id @Column(length = 36, columnDefinition = "CHAR(36)") private String id;
    @Column(name = "booking_id", nullable = false, length = 36, columnDefinition = "CHAR(36)") private String bookingId;
    @Column(name = "old_end", nullable = false) private Instant oldEnd;
    @Column(name = "new_end", nullable = false) private Instant newEnd;
    @Column(name = "expected_usage", nullable = false, precision = 14, scale = 3) private BigDecimal expectedUsage;
    @Column(name = "additional_due", nullable = false, precision = 19, scale = 2) private BigDecimal additionalDue;
    @Column(nullable = false, columnDefinition = "JSON") private String snapshot;
    @Column(nullable = false, length = 32) private String status;
    @Column(name = "hold_until") private Instant holdUntil;
    @Column(name = "payment_ref", length = 36, columnDefinition = "CHAR(36)") private String paymentRef;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private Long version;

    protected RentalExtension() {}
    public RentalExtension(String bookingId, Instant oldEnd, Instant newEnd, BigDecimal expectedUsage,
                           BigDecimal additionalDue, String snapshot, String status, Instant holdUntil) {
        this.id = UUID.randomUUID().toString();
        this.bookingId = bookingId;
        this.oldEnd = oldEnd;
        this.newEnd = newEnd;
        this.expectedUsage = expectedUsage;
        this.additionalDue = additionalDue;
        this.snapshot = snapshot;
        this.status = status;
        this.holdUntil = holdUntil;
    }

    @PrePersist void onCreate() { Instant n = Instant.now(); createdAt = n; updatedAt = n; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public Instant getOldEnd() { return oldEnd; }
    public Instant getNewEnd() { return newEnd; }
    public BigDecimal getAdditionalDue() { return additionalDue; }
    public String getStatus() { return status; }
    public void setStatus(String s) { this.status = s; }
    public void setHoldUntil(Instant t) { this.holdUntil = t; }
}
