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
@Table(name = "categories")
public class Category {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(nullable = false, unique = true, length = 60)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CategoryStatus status = CategoryStatus.ACTIVE;

    @Column(name = "schema_version", nullable = false)
    private int schemaVersion = 1;

    @Column(name = "allowed_units", nullable = false, columnDefinition = "JSON")
    private String allowedUnits;

    @Column(name = "eligibility_note", columnDefinition = "TEXT")
    private String eligibilityNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected Category() {
    }

    public Category(String code, String name, String description, String allowedUnits, String eligibilityNote) {
        this.id = UUID.randomUUID().toString();
        this.code = code;
        this.name = name;
        this.description = description;
        this.status = CategoryStatus.ACTIVE;
        this.schemaVersion = 1;
        this.allowedUnits = allowedUnits;
        this.eligibilityNote = eligibilityNote;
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
    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public CategoryStatus getStatus() { return status; }
    public void setStatus(CategoryStatus status) { this.status = status; }
    public int getSchemaVersion() { return schemaVersion; }
    public void bumpSchemaVersion() { this.schemaVersion++; }
    public String getAllowedUnits() { return allowedUnits; }
    public String getEligibilityNote() { return eligibilityNote; }
    public Long getVersion() { return version; }
}
