-- Rento v2 Core Service (rento_core) — Handover OTP, Usage, Extensions, Return Inspection (Section 10.4)
CREATE TABLE handovers (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    booking_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    condition_report JSON NOT NULL,
    owner_ack_at DATETIME(6) NULL,
    renter_ack_at DATETIME(6) NULL,
    completed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_handovers_booking UNIQUE (booking_id),
    CONSTRAINT fk_handovers_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE handover_challenges (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    handover_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    otp_hash CHAR(64) NOT NULL,
    salt VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    used_at DATETIME(6) NULL,
    revoked_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_hc_handover FOREIGN KEY (handover_id) REFERENCES handovers (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_hc_handover_expires ON handover_challenges (handover_id, expires_at);

CREATE TABLE usage_records (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    booking_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    kind VARCHAR(16) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    reading DECIMAL(14, 3) NOT NULL,
    observed_at DATETIME(6) NOT NULL,
    submitted_by CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    state VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED',
    accepted_by CHAR(36) COLLATE utf8mb4_bin NULL,
    supersedes_id CHAR(36) COLLATE utf8mb4_bin NULL,
    evidence_key VARCHAR(512) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_usage_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE RESTRICT,
    CONSTRAINT fk_usage_supersedes FOREIGN KEY (supersedes_id) REFERENCES usage_records (id) ON DELETE RESTRICT,
    CONSTRAINT chk_usage_kind CHECK (kind IN ('INITIAL', 'INTERIM', 'FINAL')),
    CONSTRAINT chk_usage_state CHECK (state IN ('SUBMITTED', 'ACCEPTED', 'REJECTED')),
    CONSTRAINT chk_usage_reading CHECK (reading >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_usage_booking_kind_state ON usage_records (booking_id, kind, state);

CREATE TABLE rental_extensions (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    booking_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    old_end DATETIME(6) NOT NULL,
    new_end DATETIME(6) NOT NULL,
    expected_usage DECIMAL(14, 3) NOT NULL DEFAULT 0.000,
    additional_due DECIMAL(19, 2) NOT NULL DEFAULT 0.00,
    snapshot JSON NOT NULL,
    status VARCHAR(32) NOT NULL,
    hold_until DATETIME(6) NULL,
    payment_ref CHAR(36) COLLATE utf8mb4_bin NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_ext_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE RESTRICT,
    CONSTRAINT chk_ext_dates CHECK (new_end > old_end),
    CONSTRAINT chk_ext_due CHECK (additional_due >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_ext_booking_status ON rental_extensions (booking_id, status);

CREATE TABLE return_inspections (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    booking_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    condition_report JSON NOT NULL,
    claimed_damage DECIMAL(19, 2) NOT NULL DEFAULT 0.00,
    claim_reason TEXT NULL,
    physical_ack_at DATETIME(6) NULL,
    owner_ack_at DATETIME(6) NULL,
    renter_ack_at DATETIME(6) NULL,
    proposed_breakdown JSON NOT NULL,
    resolution_deadline DATETIME(6) NOT NULL,
    final_breakdown JSON NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_ri_booking UNIQUE (booking_id),
    CONSTRAINT fk_ri_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE RESTRICT,
    CONSTRAINT chk_ri_damage CHECK (claimed_damage >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
