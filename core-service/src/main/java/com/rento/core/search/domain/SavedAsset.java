package com.rento.core.search.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "saved_assets")
public class SavedAsset {

    @EmbeddedId
    private SavedAssetId id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SavedAsset() {
    }

    public SavedAsset(String userId, String assetId) {
        this.id = new SavedAssetId(userId, assetId);
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public SavedAssetId getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }
}
