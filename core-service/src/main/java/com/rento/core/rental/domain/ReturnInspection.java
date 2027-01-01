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
@Table(name = "return_inspections")
public class ReturnInspection {
    @Id @Column(length = 36, columnDefinition = "CHAR(36)") private String id;
    @Column(name = "booking_id", nullable = false, unique = true, length = 36, columnDefinition = "CHAR(36)") private String bookingId;
    @Column(name = "condition_report", nullable = false, columnDefinition = "JSON") private String conditionReport;
    @Column(name = "claimed_damage", nullable = false, precision = 19, scale = 2) private BigDecimal claimedDamage;
    @Column(name = "claim_reason", columnDefinition = "TEXT") private String claimReason;
    @Column(name = "physical_ack_at") private Instant physicalAckAt;
    @Column(name = "owner_ack_at") private Instant ownerAckAt;
    @Column(name = "renter_ack_at") private Instant renterAckAt;
    @Column(name = "proposed_breakdown", nullable = false, columnDefinition = "JSON") private String proposedBreakdown;
    @Column(name = "resolution_deadline", nullable = false) private Instant resolutionDeadline;
    @Column(name = "final_breakdown", columnDefinition = "JSON") private String finalBreakdown;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private Long version;

    protected ReturnInspection() {}
    public ReturnInspection(String bookingId, String conditionReport, BigDecimal claimedDamage, String claimReason,
                            String proposedBreakdown, Instant ownerAckAt, Instant resolutionDeadline) {
        this.id = UUID.randomUUID().toString();
        this.bookingId = bookingId;
        this.conditionReport = conditionReport;
        this.claimedDamage = claimedDamage;
        this.claimReason = claimReason;
        this.proposedBreakdown = proposedBreakdown;
        this.ownerAckAt = ownerAckAt;
        this.resolutionDeadline = resolutionDeadline;
    }

    @PrePersist void onCreate() { Instant n = Instant.now(); createdAt = n; updatedAt = n; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public BigDecimal getClaimedDamage() { return claimedDamage; }
    public Instant getPhysicalAckAt() { return physicalAckAt; }
    public void setPhysicalAckAt(Instant t) { this.physicalAckAt = t; }
    public Long getVersion() { return version; }
}
