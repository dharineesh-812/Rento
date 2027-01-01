package com.rento.core.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "asset_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String assetId;

    @Column(name = "owner_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String ownerId;

    @Column(name = "renter_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String renterId;

    @Column(name = "quote_id", nullable = false, unique = true, length = 36, columnDefinition = "CHAR(36)")
    private String quoteId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BookingStatus status;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(name = "original_end_at", nullable = false)
    private Instant originalEndAt;

    @Column(name = "hold_until")
    private Instant holdUntil;

    @Column(name = "pricing_snapshot", nullable = false, columnDefinition = "JSON")
    private String pricingSnapshot;

    @Column(name = "upfront_rent", nullable = false, precision = 19, scale = 2)
    private BigDecimal upfrontRent;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal deposit;

    @Column(name = "expected_usage", nullable = false, precision = 14, scale = 3)
    private BigDecimal expectedUsage;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "actual_handover_at")
    private Instant actualHandoverAt;

    @Column(name = "actual_return_at")
    private Instant actualReturnAt;

    @Column(name = "payment_ref", length = 36, columnDefinition = "CHAR(36)")
    private String paymentRef;

    @Column(name = "settlement_ref", length = 36, columnDefinition = "CHAR(36)")
    private String settlementRef;

    @Column(name = "cancel_reason", columnDefinition = "TEXT")
    private String cancelReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected Booking() {
    }

    public Booking(
            String assetId, String ownerId, String renterId, String quoteId,
            Instant startAt, Instant endAt, Instant holdUntil,
            String pricingSnapshot, BigDecimal upfrontRent, BigDecimal deposit, BigDecimal expectedUsage) {
        this.id = UUID.randomUUID().toString();
        this.assetId = assetId;
        this.ownerId = ownerId;
        this.renterId = renterId;
        this.quoteId = quoteId;
        this.status = BookingStatus.REQUESTED;
        this.startAt = startAt;
        this.endAt = endAt;
        this.originalEndAt = endAt;
        this.holdUntil = holdUntil;
        this.pricingSnapshot = pricingSnapshot;
        this.upfrontRent = upfrontRent;
        this.deposit = deposit;
        this.expectedUsage = expectedUsage;
        this.currency = "INR";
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

    public String getId() { return id; }
    public String getAssetId() { return assetId; }
    public String getOwnerId() { return ownerId; }
    public String getRenterId() { return renterId; }
    public String getQuoteId() { return quoteId; }
    public BookingStatus getStatus() { return status; }
    public void setStatus(BookingStatus status) { this.status = status; }
    public Instant getStartAt() { return startAt; }
    public Instant getEndAt() { return endAt; }
    public void setEndAt(Instant endAt) { this.endAt = endAt; }
    public Instant getOriginalEndAt() { return originalEndAt; }
    public Instant getActualHandoverAt() { return actualHandoverAt; }
    public void setActualHandoverAt(Instant actualHandoverAt) { this.actualHandoverAt = actualHandoverAt; }
    public Instant getActualReturnAt() { return actualReturnAt; }
    public void setActualReturnAt(Instant actualReturnAt) { this.actualReturnAt = actualReturnAt; }
    public Instant getHoldUntil() { return holdUntil; }
    public void setHoldUntil(Instant holdUntil) { this.holdUntil = holdUntil; }
    public String getPricingSnapshot() { return pricingSnapshot; }
    public BigDecimal getUpfrontRent() { return upfrontRent; }
    public BigDecimal getDeposit() { return deposit; }
    public BigDecimal getExpectedUsage() { return expectedUsage; }
    public String getCurrency() { return currency; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getVersion() { return version; }
}
