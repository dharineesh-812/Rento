package com.rento.core.catalogue.domain;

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
@Table(name = "assets")
public class Asset {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "owner_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String ownerId;

    @Column(name = "category_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String categoryId;

    @Column(name = "category_version", nullable = false)
    private int categoryVersion;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "condition_code", nullable = false, length = 20)
    private ConditionCode conditionCode;

    @Column(name = "replacement_value", nullable = false, precision = 19, scale = 2)
    private BigDecimal replacementValue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private AssetStatus status = AssetStatus.DRAFT;

    @Column(name = "current_pricing_rule_id", length = 36, columnDefinition = "CHAR(36)")
    private String currentPricingRuleId;

    @Column(name = "available_from")
    private Instant availableFrom;

    @Column(name = "available_until")
    private Instant availableUntil;

    @Column(name = "moderation_reason", columnDefinition = "TEXT")
    private String moderationReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected Asset() {
    }

    public Asset(
            String ownerId, String categoryId, int categoryVersion, String title,
            String description, ConditionCode conditionCode, BigDecimal replacementValue) {
        this.id = UUID.randomUUID().toString();
        this.ownerId = ownerId;
        this.categoryId = categoryId;
        this.categoryVersion = categoryVersion;
        this.title = title;
        this.description = description;
        this.conditionCode = conditionCode;
        this.replacementValue = replacementValue;
        this.status = AssetStatus.DRAFT;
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
    public String getOwnerId() { return ownerId; }
    public String getCategoryId() { return categoryId; }
    public int getCategoryVersion() { return categoryVersion; }
    public void setCategoryVersion(int categoryVersion) { this.categoryVersion = categoryVersion; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public ConditionCode getConditionCode() { return conditionCode; }
    public void setConditionCode(ConditionCode conditionCode) { this.conditionCode = conditionCode; }
    public BigDecimal getReplacementValue() { return replacementValue; }
    public void setReplacementValue(BigDecimal replacementValue) { this.replacementValue = replacementValue; }
    public AssetStatus getStatus() { return status; }
    public void setStatus(AssetStatus status) { this.status = status; }
    public String getCurrentPricingRuleId() { return currentPricingRuleId; }
    public void setCurrentPricingRuleId(String id) { this.currentPricingRuleId = id; }
    public String getModerationReason() { return moderationReason; }
    public void setModerationReason(String moderationReason) { this.moderationReason = moderationReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
}
