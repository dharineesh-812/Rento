package com.rento.core.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "price_quotes")
public class PriceQuote {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "asset_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String assetId;

    @Column(name = "renter_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String renterId;

    @Column(name = "pricing_rule_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String pricingRuleId;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(name = "expected_usage", nullable = false, precision = 14, scale = 3)
    private BigDecimal expectedUsage;

    @Column(nullable = false, columnDefinition = "JSON")
    private String snapshot;

    @Column(nullable = false, columnDefinition = "JSON")
    private String breakdown;

    @Column(name = "total_due", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalDue;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PriceQuote() {
    }

    public PriceQuote(
            String assetId, String renterId, String pricingRuleId, Instant startAt, Instant endAt,
            BigDecimal expectedUsage, String snapshot, String breakdown, BigDecimal totalDue, Instant expiresAt) {
        this.id = UUID.randomUUID().toString();
        this.assetId = assetId;
        this.renterId = renterId;
        this.pricingRuleId = pricingRuleId;
        this.startAt = startAt;
        this.endAt = endAt;
        this.expectedUsage = expectedUsage;
        this.snapshot = snapshot;
        this.breakdown = breakdown;
        this.totalDue = totalDue;
        this.currency = "INR";
        this.expiresAt = expiresAt;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public String getAssetId() { return assetId; }
    public String getRenterId() { return renterId; }
    public String getPricingRuleId() { return pricingRuleId; }
    public Instant getStartAt() { return startAt; }
    public Instant getEndAt() { return endAt; }
    public BigDecimal getExpectedUsage() { return expectedUsage; }
    public String getSnapshot() { return snapshot; }
    public String getBreakdown() { return breakdown; }
    public BigDecimal getTotalDue() { return totalDue; }
    public String getCurrency() { return currency; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUsedAt() { return usedAt; }
    public void markUsed(Instant when) { this.usedAt = when; }
}
