package com.rento.core.catalogue.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "asset_images")
public class AssetImage {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "asset_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String assetId;

    @Column(name = "object_key", nullable = false, unique = true, length = 512)
    private String objectKey;

    @Column(name = "mime_type", nullable = false, length = 50)
    private String mimeType;

    @Column(nullable = false)
    private int bytes;

    @Column(nullable = false)
    private int position;

    @Column(name = "alt_text", length = 200)
    private String altText;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected AssetImage() {
    }

    public AssetImage(String assetId, String objectKey, String mimeType, int bytes, int position, String altText) {
        this.id = UUID.randomUUID().toString();
        this.assetId = assetId;
        this.objectKey = objectKey;
        this.mimeType = mimeType;
        this.bytes = bytes;
        this.position = position;
        this.altText = altText;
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
    public String getObjectKey() { return objectKey; }
    public String getMimeType() { return mimeType; }
    public int getBytes() { return bytes; }
    public int getPosition() { return position; }
    public String getAltText() { return altText; }
}
