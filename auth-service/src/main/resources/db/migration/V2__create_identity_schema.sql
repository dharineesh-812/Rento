-- Rento v2 Auth Service (rento_auth) — Identity Schema (Section 10.3)
-- Never edit V1__baseline.sql. All IDs are application-generated UUID CHAR(36), UTC DATETIME(6).

CREATE TABLE users (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'SUSPENDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_users_status ON users (status);

CREATE TABLE roles (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    code VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_roles_code UNIQUE (code),
    CONSTRAINT chk_roles_code CHECK (code IN ('USER', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO roles (id, code, created_at, updated_at, version) VALUES
    ('00000000-0000-0000-0000-000000000001', 'USER', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0),
    ('00000000-0000-0000-0000-000000000002', 'ADMIN', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0);

CREATE TABLE user_roles (
    user_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    role_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_profiles (
    user_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NULL,
    avatar_key VARCHAR(512) NULL,
    owner_verification VARCHAR(20) NOT NULL DEFAULT 'UNVERIFIED',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_user_profiles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT chk_user_profiles_verification CHECK (owner_verification IN ('UNVERIFIED', 'PENDING', 'VERIFIED', 'REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_addresses (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    user_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    line1 VARCHAR(200) NOT NULL,
    city VARCHAR(80) NOT NULL,
    locality VARCHAR(100) NOT NULL,
    postal_code VARCHAR(12) NOT NULL,
    state VARCHAR(80) NOT NULL,
    country CHAR(2) NOT NULL DEFAULT 'IN',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_user_addresses_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_user_addresses_user ON user_addresses (user_id);

CREATE TABLE refresh_tokens (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    user_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    family_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    token_hash CHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,
    replaced_by CHAR(36) COLLATE utf8mb4_bin NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_refresh_tokens_replaced_by FOREIGN KEY (replaced_by) REFERENCES refresh_tokens (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_refresh_tokens_family_expires ON refresh_tokens (family_id, expires_at);
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);

CREATE TABLE password_reset_tokens (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    user_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    token_hash CHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_password_reset_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_password_reset_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_password_reset_tokens_expires ON password_reset_tokens (expires_at);

CREATE TABLE verification_requests (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    user_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    note TEXT NULL,
    evidence_key VARCHAR(512) NULL,
    reviewed_by CHAR(36) COLLATE utf8mb4_bin NULL,
    reviewed_at DATETIME(6) NULL,
    reason TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_verification_requests_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_verification_requests_reviewer FOREIGN KEY (reviewed_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT chk_verification_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_verification_requests_user_status ON verification_requests (user_id, status);

CREATE TABLE audit_logs (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    actor_id CHAR(36) COLLATE utf8mb4_bin NULL,
    action VARCHAR(60) NOT NULL,
    subject_id CHAR(36) COLLATE utf8mb4_bin NULL,
    reason TEXT NULL,
    trace_id VARCHAR(64) NOT NULL,
    data JSON NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_audit_logs_actor_created ON audit_logs (actor_id, created_at);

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
    PRIMARY KEY (id),
    CONSTRAINT chk_outbox_state CHECK (state IN ('PENDING', 'PUBLISHED', 'FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_outbox_state_next ON outbox_events (state, next_attempt_at);
