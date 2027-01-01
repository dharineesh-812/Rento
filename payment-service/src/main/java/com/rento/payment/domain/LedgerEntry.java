package com.rento.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "batch_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String batchId;

    @Column(name = "account_code", nullable = false, length = 40)
    private String accountCode;

    @Column(nullable = false, length = 6)
    private String direction;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "owner_id", length = 36, columnDefinition = "CHAR(36)")
    private String ownerId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LedgerEntry() {
    }

    public LedgerEntry(String batchId, String accountCode, String direction, BigDecimal amount, String ownerId) {
        this.id = UUID.randomUUID().toString();
        this.batchId = batchId;
        this.accountCode = accountCode;
        this.direction = direction;
        this.amount = amount;
        this.ownerId = ownerId;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public String getDirection() { return direction; }
    public BigDecimal getAmount() { return amount; }
}
