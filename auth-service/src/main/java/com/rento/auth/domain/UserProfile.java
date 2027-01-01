package com.rento.auth.domain;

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

@Entity
@Table(name = "user_profiles")
public class UserProfile {

    @Id
    @Column(name = "user_id", length = 36, columnDefinition = "CHAR(36)")
    private String userId;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(length = 20)
    private String phone;

    @Column(name = "avatar_key", length = 512)
    private String avatarKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_verification", nullable = false, length = 20)
    private OwnerVerificationStatus ownerVerification = OwnerVerificationStatus.UNVERIFIED;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected UserProfile() {
    }

    public UserProfile(String userId, String displayName) {
        this.userId = userId;
        this.displayName = displayName;
        this.ownerVerification = OwnerVerificationStatus.UNVERIFIED;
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

    public String getUserId() {
        return userId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAvatarKey() {
        return avatarKey;
    }

    public OwnerVerificationStatus getOwnerVerification() {
        return ownerVerification;
    }

    public void setOwnerVerification(OwnerVerificationStatus ownerVerification) {
        this.ownerVerification = ownerVerification;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }
}
