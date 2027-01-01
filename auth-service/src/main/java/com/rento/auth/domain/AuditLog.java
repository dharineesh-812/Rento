package com.rento.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @Column(length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "actor_id", length = 36, columnDefinition = "CHAR(36)")
    private String actorId;

    @Column(nullable = false, length = 60)
    private String action;

    @Column(name = "subject_id", length = 36, columnDefinition = "CHAR(36)")
    private String subjectId;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "trace_id", nullable = false, length = 64)
    private String traceId;

    @Column(columnDefinition = "JSON")
    private String data;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AuditLog() {
    }

    public AuditLog(String actorId, String action, String subjectId, String reason, String traceId, String data) {
        this.id = UUID.randomUUID().toString();
        this.actorId = actorId;
        this.action = action;
        this.subjectId = subjectId;
        this.reason = reason;
        this.traceId = traceId;
        this.data = data;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public String getAction() {
        return action;
    }
}
