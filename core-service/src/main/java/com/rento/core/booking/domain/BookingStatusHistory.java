package com.rento.core.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "booking_status_history")
public class BookingStatusHistory {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "booking_id", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private String bookingId;

    @Column(name = "from_status", length = 32)
    private String fromStatus;

    @Column(name = "to_status", nullable = false, length = 32)
    private String toStatus;

    @Column(name = "actor_id", length = 36, columnDefinition = "CHAR(36)")
    private String actorId;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "trace_id", nullable = false, length = 64)
    private String traceId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected BookingStatusHistory() {
    }

    public BookingStatusHistory(
            String bookingId, String fromStatus, String toStatus, String actorId, String reason, String traceId) {
        this.id = UUID.randomUUID().toString();
        this.bookingId = bookingId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.actorId = actorId;
        this.reason = reason;
        this.traceId = traceId;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }
}
