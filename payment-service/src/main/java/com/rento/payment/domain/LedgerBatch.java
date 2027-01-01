package com.rento.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_batches")
public class LedgerBatch {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "booking_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String bookingId;

    @Column(name = "business_ref", nullable = false, unique = true, length = 150)
    private String businessRef;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "batch_type", nullable = false, length = 20)
    private String batchType;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LedgerBatch() {
    }

    public LedgerBatch(String bookingId, String businessRef, String batchType) {
        this.id = UUID.randomUUID().toString();
        this.bookingId = bookingId;
        this.businessRef = businessRef;
        this.currency = "INR";
        this.batchType = batchType;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
}
