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
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "category_attributes")
public class CategoryAttribute {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "category_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String categoryId;

    @Column(nullable = false, length = 60)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "value_type", nullable = false, length = 20)
    private AttributeValueType valueType;

    @Column(nullable = false)
    private boolean required;

    @Column(nullable = false)
    private boolean searchable;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "constraints_json", nullable = false, columnDefinition = "JSON")
    private String constraintsJson;

    @Column(nullable = false)
    private int position;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected CategoryAttribute() {
    }

    public CategoryAttribute(
            String categoryId, String code, String name, AttributeValueType valueType,
            boolean required, boolean searchable, String constraintsJson, int position) {
        this.id = UUID.randomUUID().toString();
        this.categoryId = categoryId;
        this.code = code;
        this.name = name;
        this.valueType = valueType;
        this.required = required;
        this.searchable = searchable;
        this.active = true;
        this.constraintsJson = constraintsJson;
        this.position = position;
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
    public String getCategoryId() { return categoryId; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public AttributeValueType getValueType() { return valueType; }
    public boolean isRequired() { return required; }
    public void setRequired(boolean required) { this.required = required; }
    public boolean isSearchable() { return searchable; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public String getConstraintsJson() { return constraintsJson; }
    public void setConstraintsJson(String constraintsJson) { this.constraintsJson = constraintsJson; }
    public int getPosition() { return position; }
    public Long getVersion() { return version; }
}
