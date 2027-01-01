package com.rento.core.catalogue.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "asset_attribute_values")
public class AssetAttributeValue {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "asset_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String assetId;

    @Column(name = "attribute_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String attributeId;

    @Column(name = "string_value", length = 500)
    private String stringValue;

    @Column(name = "number_value", precision = 14, scale = 3)
    private BigDecimal numberValue;

    @Column(name = "boolean_value")
    private Boolean booleanValue;

    @Column(name = "date_value")
    private LocalDate dateValue;

    @Column(name = "json_value", columnDefinition = "JSON")
    private String jsonValue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected AssetAttributeValue() {
    }

    public AssetAttributeValue(String assetId, String attributeId) {
        this.id = UUID.randomUUID().toString();
        this.assetId = assetId;
        this.attributeId = attributeId;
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

    public void clearValues() {
        this.stringValue = null;
        this.numberValue = null;
        this.booleanValue = null;
        this.dateValue = null;
        this.jsonValue = null;
    }

    public String getId() { return id; }
    public String getAssetId() { return assetId; }
    public String getAttributeId() { return attributeId; }
    public String getStringValue() { return stringValue; }
    public void setStringValue(String v) { clearValues(); this.stringValue = v; }
    public BigDecimal getNumberValue() { return numberValue; }
    public void setNumberValue(BigDecimal v) { clearValues(); this.numberValue = v; }
    public Boolean getBooleanValue() { return booleanValue; }
    public void setBooleanValue(Boolean v) { clearValues(); this.booleanValue = v; }
    public LocalDate getDateValue() { return dateValue; }
    public void setDateValue(LocalDate v) { clearValues(); this.dateValue = v; }
    public String getJsonValue() { return jsonValue; }
    public void setJsonValue(String v) { clearValues(); this.jsonValue = v; }
}
