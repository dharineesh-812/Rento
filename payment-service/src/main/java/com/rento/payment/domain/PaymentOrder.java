package com.rento.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_orders")
public class PaymentOrder {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "booking_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String bookingId;

    @Column(name = "payer_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String payerId;

    @Column(name = "instruction_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String instructionId;

    @Column(nullable = false, length = 20)
    private String purpose;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(nullable = false, length = 20)
    private String provider;

    @Column(name = "provider_order_id", length = 150)
    private String providerOrderId;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "refund_state", nullable = false, length = 20)
    private String refundState = "NONE";

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "request_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String requestHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected PaymentOrder() {
    }

    public PaymentOrder(
            String bookingId, String payerId, String instructionId, String purpose,
            BigDecimal amount, String provider, String providerOrderId, Instant expiresAt, String requestHash) {
        this.id = UUID.randomUUID().toString();
        this.bookingId = bookingId;
        this.payerId = payerId;
        this.instructionId = instructionId;
        this.purpose = purpose;
        this.amount = amount;
        this.currency = "INR";
        this.provider = provider;
        this.providerOrderId = providerOrderId;
        this.status = "PENDING";
        this.refundState = "NONE";
        this.expiresAt = expiresAt;
        this.requestHash = requestHash;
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
    public String getBookingId() { return bookingId; }
    public String getPayerId() { return payerId; }
    public String getInstructionId() { return instructionId; }
    public String getPurpose() { return purpose; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getProvider() { return provider; }
    public String getProviderOrderId() { return providerOrderId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRefundState() { return refundState; }
    public Instant getExpiresAt() { return expiresAt; }
    public String getRequestHash() { return requestHash; }
    public Instant getCreatedAt() { return createdAt; }
}
