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

@Entity
@Table(name = "asset_locations")
public class AssetLocation {

    @Id
    @Column(name = "asset_id", length = 36, columnDefinition = "CHAR(36)")
    private String assetId;

    @Column(nullable = false, length = 80)
    private String city;

    @Column(nullable = false, length = 100)
    private String locality;

    @Column(nullable = false, length = 80)
    private String state;

    @Column(name = "postal_code", nullable = false, length = 12)
    private String postalCode;

    @Column(name = "pickup_address", nullable = false, length = 300)
    private String pickupAddress;

    @Column(name = "public_lat", precision = 9, scale = 6)
    private BigDecimal publicLat;

    @Column(name = "public_lng", precision = 9, scale = 6)
    private BigDecimal publicLng;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected AssetLocation() {
    }

    public AssetLocation(String assetId, String city, String locality, String state,
                         String postalCode, String pickupAddress, BigDecimal publicLat, BigDecimal publicLng) {
        this.assetId = assetId;
        this.city = city;
        this.locality = locality;
        this.state = state;
        this.postalCode = postalCode;
        this.pickupAddress = pickupAddress;
        this.publicLat = publicLat;
        this.publicLng = publicLng;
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

    public void update(String city, String locality, String state, String postalCode,
                       String pickupAddress, BigDecimal publicLat, BigDecimal publicLng) {
        this.city = city;
        this.locality = locality;
        this.state = state;
        this.postalCode = postalCode;
        this.pickupAddress = pickupAddress;
        this.publicLat = publicLat;
        this.publicLng = publicLng;
    }

    public String getAssetId() { return assetId; }
    public String getCity() { return city; }
    public String getLocality() { return locality; }
    public String getState() { return state; }
    public String getPostalCode() { return postalCode; }
    public String getPickupAddress() { return pickupAddress; }
    public BigDecimal getPublicLat() { return publicLat; }
    public BigDecimal getPublicLng() { return publicLng; }
}
