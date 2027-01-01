package com.rento.core.rental.domain;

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
@Table(name = "handover_challenges")
public class HandoverChallenge {
    @Id @Column(length = 36, columnDefinition = "CHAR(36)") private String id;
    @Column(name = "handover_id", nullable = false, length = 36, columnDefinition = "CHAR(36)") private String handoverId;
    @Column(name = "otp_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)") private String otpHash;
    @Column(nullable = false, length = 64) private String salt;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(nullable = false) private int attempts = 0;
    @Column(name = "used_at") private Instant usedAt;
    @Column(name = "revoked_at") private Instant revokedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private Long version;

    protected HandoverChallenge() {}
    public HandoverChallenge(String handoverId, String otpHash, String salt, Instant expiresAt) {
        this.id = UUID.randomUUID().toString();
        this.handoverId = handoverId;
        this.otpHash = otpHash;
        this.salt = salt;
        this.expiresAt = expiresAt;
    }

    @PrePersist void onCreate() { Instant n = Instant.now(); createdAt = n; updatedAt = n; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public String getId() { return id; }
    public String getOtpHash() { return otpHash; }
    public String getSalt() { return salt; }
    public Instant getExpiresAt() { return expiresAt; }
    public int getAttempts() { return attempts; }
    public void incrementAttempts() { this.attempts++; }
    public Instant getUsedAt() { return usedAt; }
    public void markUsed(Instant t) { this.usedAt = t; }
    public Instant getRevokedAt() { return revokedAt; }
    public void revoke(Instant t) { this.revokedAt = t; }
}
