package com.rento.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "idempotency_keys")
public class IdempotencyKey {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "actor_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String actorId;

    @Column(nullable = false, length = 80)
    private String operation;

    @Column(name = "request_key", nullable = false, length = 100)
    private String requestKey;

    @Column(name = "request_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String requestHash;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "response_code")
    private Integer responseCode;

    @Column(name = "response_body", columnDefinition = "JSON")
    private String responseBody;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected IdempotencyKey() {
    }

    public IdempotencyKey(
            String actorId, String operation, String requestKey, String requestHash,
            int responseCode, String responseBody, Instant expiresAt) {
        this.id = UUID.randomUUID().toString();
        this.actorId = actorId;
        this.operation = operation;
        this.requestKey = requestKey;
        this.requestHash = requestHash;
        this.status = "COMPLETED";
        this.responseCode = responseCode;
        this.responseBody = responseBody;
        this.expiresAt = expiresAt;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public String getRequestHash() { return requestHash; }
    public Integer getResponseCode() { return responseCode; }
    public String getResponseBody() { return responseBody; }
}
