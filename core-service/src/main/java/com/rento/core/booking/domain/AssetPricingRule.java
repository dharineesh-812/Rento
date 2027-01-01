package com.rento.core.booking.domain;

import com.rento.core.booking.service.PriceCalculator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "asset_pricing_rules")
public class AssetPricingRule {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "asset_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String assetId;

    @Column(name = "rule_version", nullable = false)
    private int ruleVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PricingModel model;

    @Enumerated(EnumType.STRING)
    @Column(name = "duration_unit", nullable = false, length = 20)
    private DurationUnit durationUnit;

    @Column(name = "unit_rate", nullable = false, precision = 19, scale = 4)
    private BigDecimal unitRate;

    @Column(name = "min_units", nullable = false)
    private int minUnits;

    @Column(name = "max_units", nullable = false)
    private int maxUnits;

    @Column(name = "min_charge", nullable = false, precision = 19, scale = 2)
    private BigDecimal minCharge;

    @Enumerated(EnumType.STRING)
    @Column(name = "usage_unit", nullable = false, length = 20)
    private UsageUnit usageUnit;

    @Column(name = "included_qty", nullable = false, precision = 14, scale = 3)
    private BigDecimal includedQty;

    @Column(name = "usage_rate", nullable = false, precision = 19, scale = 4)
    private BigDecimal usageRate;

    @Column(name = "discount_threshold")
    private Integer discountThreshold;

    @Column(name = "discount_bps", nullable = false)
    private int discountBps;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal deposit;

    @Column(name = "grace_minutes", nullable = false)
    private int graceMinutes;

    @Column(name = "late_hourly_rate", nullable = false, precision = 19, scale = 4)
    private BigDecimal lateHourlyRate;

    @Column(name = "event_max_hours")
    private Integer eventMaxHours;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AssetPricingRule() {
    }

    public AssetPricingRule(
            String assetId, int ruleVersion, PricingModel model, DurationUnit durationUnit,
            BigDecimal unitRate, int minUnits, int maxUnits, BigDecimal minCharge,
            UsageUnit usageUnit, BigDecimal includedQty, BigDecimal usageRate,
            Integer discountThreshold, int discountBps, BigDecimal deposit,
            int graceMinutes, BigDecimal lateHourlyRate, Integer eventMaxHours) {
        this.id = UUID.randomUUID().toString();
        this.assetId = assetId;
        this.ruleVersion = ruleVersion;
        this.model = model;
        this.durationUnit = durationUnit;
        this.unitRate = unitRate;
        this.minUnits = minUnits;
        this.maxUnits = maxUnits;
        this.minCharge = minCharge;
        this.usageUnit = usageUnit;
        this.includedQty = includedQty;
        this.usageRate = usageRate;
        this.discountThreshold = discountThreshold;
        this.discountBps = discountBps;
        this.deposit = deposit;
        this.graceMinutes = graceMinutes;
        this.lateHourlyRate = lateHourlyRate;
        this.eventMaxHours = eventMaxHours;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public PriceCalculator.RuleSpec toSpec() {
        return new PriceCalculator.RuleSpec(
                model, durationUnit, unitRate, minUnits, maxUnits, minCharge,
                usageUnit, includedQty, usageRate, discountThreshold, discountBps,
                deposit, graceMinutes, lateHourlyRate, eventMaxHours);
    }

    public String getId() { return id; }
    public String getAssetId() { return assetId; }
    public int getRuleVersion() { return ruleVersion; }
    public PricingModel getModel() { return model; }
    public DurationUnit getDurationUnit() { return durationUnit; }
    public BigDecimal getUnitRate() { return unitRate; }
    public BigDecimal getDeposit() { return deposit; }
}
