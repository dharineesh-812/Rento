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
@Table(name = "payment_transactions")
public class PaymentTransaction {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "order_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String orderId;

    @Column(name = "provider_payment_id", nullable = false, unique = true, length = 150)
    private String providerPaymentId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "failure_code", length = 60)
    private String failureCode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected PaymentTransaction() {
    }

    public PaymentTransaction(
            String orderId, String providerPaymentId, BigDecimal amount, String status, Instant verifiedAt,
            String failureCode) {
        this.id = UUID.randomUUID().toString();
        this.orderId = orderId;
        this.providerPaymentId = providerPaymentId;
        this.amount = amount;
        this.currency = "INR";
        this.status = status;
        this.verifiedAt = verifiedAt;
        this.failureCode = failureCode;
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
    public String getOrderId() { return orderId; }
    public String getProviderPaymentId() { return providerPaymentId; }
    public BigDecimal getAmount() { return amount; }
    public String getStatus() { return status; }
}
