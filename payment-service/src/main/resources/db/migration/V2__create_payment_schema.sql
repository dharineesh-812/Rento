-- Rento v2 Payment Service (rento_payment) — Orders, Transactions, Webhooks, Refunds, Ledger (Section 10.5)
CREATE TABLE payment_orders (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    booking_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    payer_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    instruction_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    purpose VARCHAR(20) NOT NULL,
    amount DECIMAL(19, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    provider VARCHAR(20) NOT NULL,
    provider_order_id VARCHAR(150) NULL,
    status VARCHAR(20) NOT NULL,
    refund_state VARCHAR(20) NOT NULL DEFAULT 'NONE',
    expires_at DATETIME(6) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_po_purpose_instruction UNIQUE (purpose, instruction_id),
    CONSTRAINT uk_po_provider_order UNIQUE (provider, provider_order_id),
    CONSTRAINT chk_po_purpose CHECK (purpose IN ('INITIAL', 'EXTENSION', 'TOPUP')),
    CONSTRAINT chk_po_status CHECK (status IN ('CREATED', 'PENDING', 'SUCCEEDED', 'FAILED', 'EXPIRED')),
    CONSTRAINT chk_po_refund_state CHECK (refund_state IN ('NONE', 'PENDING', 'PARTIAL', 'FULL')),
    CONSTRAINT chk_po_amount CHECK (amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_po_booking ON payment_orders (booking_id);
CREATE INDEX idx_po_payer ON payment_orders (payer_id, created_at);

CREATE TABLE payment_transactions (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    order_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    provider_payment_id VARCHAR(150) NOT NULL,
    amount DECIMAL(19, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    status VARCHAR(20) NOT NULL,
    verified_at DATETIME(6) NULL,
    failure_code VARCHAR(60) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_pt_order FOREIGN KEY (order_id) REFERENCES payment_orders (id) ON DELETE RESTRICT,
    CONSTRAINT uk_pt_provider_payment UNIQUE (provider_payment_id),
    CONSTRAINT chk_pt_amount CHECK (amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_pt_order_status ON payment_transactions (order_id, status);

CREATE TABLE webhook_events (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    provider VARCHAR(20) NOT NULL,
    external_event_id VARCHAR(150) NOT NULL,
    payload_hash CHAR(64) NOT NULL,
    sanitized_payload JSON NOT NULL,
    state VARCHAR(20) NOT NULL,
    received_at DATETIME(6) NOT NULL,
    processed_at DATETIME(6) NULL,
    error VARCHAR(500) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_wh_provider_event UNIQUE (provider, external_event_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_wh_state_received ON webhook_events (state, received_at);

CREATE TABLE refunds (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    transaction_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    booking_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    instruction_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    amount DECIMAL(19, 2) NOT NULL,
    provider_refund_id VARCHAR(150) NULL,
    status VARCHAR(20) NOT NULL,
    reason VARCHAR(60) NOT NULL,
    verified_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_ref_tx FOREIGN KEY (transaction_id) REFERENCES payment_transactions (id) ON DELETE RESTRICT,
    CONSTRAINT uk_ref_inst_tx UNIQUE (instruction_id, transaction_id),
    CONSTRAINT uk_ref_provider UNIQUE (provider_refund_id),
    CONSTRAINT chk_ref_amount CHECK (amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE settlements (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    booking_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    owner_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    instruction_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    kind VARCHAR(20) NOT NULL,
    rental_revenue DECIMAL(19, 2) NOT NULL,
    damage DECIMAL(19, 2) NOT NULL DEFAULT 0.00,
    commission DECIMAL(19, 2) NOT NULL,
    owner_due DECIMAL(19, 2) NOT NULL,
    gross_due DECIMAL(19, 2) NOT NULL,
    status VARCHAR(24) NOT NULL,
    completed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_settle_booking UNIQUE (booking_id),
    CONSTRAINT uk_settle_instruction UNIQUE (instruction_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_settle_owner_status ON settlements (owner_id, status);

CREATE TABLE ledger_batches (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    booking_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    business_ref VARCHAR(150) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    batch_type VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_lb_business_ref UNIQUE (business_ref)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_lb_booking ON ledger_batches (booking_id);

CREATE TABLE ledger_entries (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    batch_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    account_code VARCHAR(40) NOT NULL,
    direction VARCHAR(6) NOT NULL,
    amount DECIMAL(19, 2) NOT NULL,
    owner_id CHAR(36) COLLATE utf8mb4_bin NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_le_batch FOREIGN KEY (batch_id) REFERENCES ledger_batches (id) ON DELETE RESTRICT,
    CONSTRAINT chk_le_dir CHECK (direction IN ('DEBIT', 'CREDIT')),
    CONSTRAINT chk_le_amount CHECK (amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_le_account_owner ON ledger_entries (account_code, owner_id);

CREATE TABLE idempotency_keys (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    actor_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    operation VARCHAR(80) NOT NULL,
    request_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL,
    response_code INT NULL,
    response_body JSON NULL,
    expires_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_idem_actor_op_key UNIQUE (actor_id, operation, request_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_idem_expires ON idempotency_keys (expires_at);

CREATE TABLE outbox_events (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    event_version INT NOT NULL DEFAULT 1,
    aggregate_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    correlation_id VARCHAR(64) NOT NULL,
    payload JSON NOT NULL,
    state VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    attempts INT NOT NULL DEFAULT 0,
    next_attempt_at DATETIME(6) NULL,
    published_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_pay_outbox_state_next ON outbox_events (state, next_attempt_at);
