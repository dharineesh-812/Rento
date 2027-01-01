-- Rento v2 Core Service (rento_core) — Pricing Rules, Quotes, and Bookings (Section 10.4)
-- Never edit V1-V3. Money DECIMAL(19,2), rates DECIMAL(19,4), qty DECIMAL(14,3), UTC DATETIME(6).

CREATE TABLE asset_pricing_rules (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    asset_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    rule_version INT NOT NULL,
    model VARCHAR(20) NOT NULL,
    duration_unit VARCHAR(20) NOT NULL,
    unit_rate DECIMAL(19, 4) NOT NULL,
    min_units INT NOT NULL DEFAULT 1,
    max_units INT NOT NULL DEFAULT 365,
    min_charge DECIMAL(19, 2) NOT NULL DEFAULT 0.00,
    usage_unit VARCHAR(20) NOT NULL DEFAULT 'NONE',
    included_qty DECIMAL(14, 3) NOT NULL DEFAULT 0.000,
    usage_rate DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    discount_threshold INT NULL,
    discount_bps INT NOT NULL DEFAULT 0,
    deposit DECIMAL(19, 2) NOT NULL DEFAULT 0.00,
    grace_minutes INT NOT NULL DEFAULT 15,
    late_hourly_rate DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    event_max_hours INT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_apr_asset FOREIGN KEY (asset_id) REFERENCES assets (id) ON DELETE RESTRICT,
    CONSTRAINT uk_apr_asset_version UNIQUE (asset_id, rule_version),
    CONSTRAINT chk_apr_model CHECK (model IN ('DURATION', 'EVENT', 'USAGE_HYBRID')),
    CONSTRAINT chk_apr_unit CHECK (duration_unit IN ('HOUR', 'DAY', 'WEEK', 'MONTH', 'EVENT')),
    CONSTRAINT chk_apr_usage_unit CHECK (usage_unit IN ('NONE', 'KM', 'OPERATING_HOUR')),
    CONSTRAINT chk_apr_bps CHECK (discount_bps >= 0 AND discount_bps <= 10000),
    CONSTRAINT chk_apr_rates CHECK (unit_rate >= 0 AND min_charge >= 0 AND usage_rate >= 0 AND deposit >= 0 AND late_hourly_rate >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE assets
    ADD CONSTRAINT fk_assets_current_pricing_rule
    FOREIGN KEY (current_pricing_rule_id) REFERENCES asset_pricing_rules (id) ON DELETE RESTRICT;

CREATE TABLE price_quotes (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    asset_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    renter_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    pricing_rule_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    start_at DATETIME(6) NOT NULL,
    end_at DATETIME(6) NOT NULL,
    expected_usage DECIMAL(14, 3) NOT NULL DEFAULT 0.000,
    snapshot JSON NOT NULL,
    breakdown JSON NOT NULL,
    total_due DECIMAL(19, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    expires_at DATETIME(6) NOT NULL,
    used_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_quotes_asset FOREIGN KEY (asset_id) REFERENCES assets (id) ON DELETE RESTRICT,
    CONSTRAINT fk_quotes_rule FOREIGN KEY (pricing_rule_id) REFERENCES asset_pricing_rules (id) ON DELETE RESTRICT,
    CONSTRAINT chk_quotes_dates CHECK (end_at > start_at),
    CONSTRAINT chk_quotes_total CHECK (total_due >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_quotes_renter_expires ON price_quotes (renter_id, expires_at);

CREATE TABLE bookings (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    asset_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    owner_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    renter_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    quote_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    status VARCHAR(32) NOT NULL,
    start_at DATETIME(6) NOT NULL,
    end_at DATETIME(6) NOT NULL,
    original_end_at DATETIME(6) NOT NULL,
    hold_until DATETIME(6) NULL,
    pricing_snapshot JSON NOT NULL,
    upfront_rent DECIMAL(19, 2) NOT NULL,
    deposit DECIMAL(19, 2) NOT NULL,
    expected_usage DECIMAL(14, 3) NOT NULL DEFAULT 0.000,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    actual_handover_at DATETIME(6) NULL,
    actual_return_at DATETIME(6) NULL,
    payment_ref CHAR(36) COLLATE utf8mb4_bin NULL,
    settlement_ref CHAR(36) COLLATE utf8mb4_bin NULL,
    cancel_reason TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_bookings_asset FOREIGN KEY (asset_id) REFERENCES assets (id) ON DELETE RESTRICT,
    CONSTRAINT fk_bookings_quote FOREIGN KEY (quote_id) REFERENCES price_quotes (id) ON DELETE RESTRICT,
    CONSTRAINT uk_bookings_quote UNIQUE (quote_id),
    CONSTRAINT chk_bookings_participants CHECK (owner_id <> renter_id),
    CONSTRAINT chk_bookings_dates CHECK (end_at > start_at),
    CONSTRAINT chk_bookings_amounts CHECK (upfront_rent >= 0 AND deposit >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_bookings_asset_status_dates ON bookings (asset_id, status, start_at, end_at);
CREATE INDEX idx_bookings_renter_status ON bookings (renter_id, status);
CREATE INDEX idx_bookings_owner_status ON bookings (owner_id, status);

CREATE TABLE booking_status_history (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    booking_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    from_status VARCHAR(32) NULL,
    to_status VARCHAR(32) NOT NULL,
    actor_id CHAR(36) COLLATE utf8mb4_bin NULL,
    reason TEXT NULL,
    trace_id VARCHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_bsh_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_bsh_booking_created ON booking_status_history (booking_id, created_at);
