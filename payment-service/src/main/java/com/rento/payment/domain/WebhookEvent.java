package com.rento.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "webhook_events")
public class WebhookEvent {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(nullable = false, length = 20)
    private String provider;

    @Column(name = "external_event_id", nullable = false, length = 150)
    private String externalEventId;

    @Column(name = "payload_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String payloadHash;

    @Column(name = "sanitized_payload", nullable = false, columnDefinition = "JSON")
    private String sanitizedPayload;

    @Column(nullable = false, length = 20)
    private String state;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Column(length = 500)
    private String error;

    protected WebhookEvent() {
    }

    public WebhookEvent(String provider, String externalEventId, String payloadHash, String sanitizedPayload) {
        this.id = UUID.randomUUID().toString();
        this.provider = provider;
        this.externalEventId = externalEventId;
        this.payloadHash = payloadHash;
        this.sanitizedPayload = sanitizedPayload;
        this.state = "RECEIVED";
        this.receivedAt = Instant.now();
    }

    public String getId() { return id; }
    public String getState() { return state; }
    public void markProcessed() { this.state = "PROCESSED"; this.processedAt = Instant.now(); }
    public void markQuarantined(String reason) { this.state = "QUARANTINED"; this.error = reason; }
}
