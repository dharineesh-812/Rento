-- Rento v2 Core Service (rento_core) — Catalogue & Multi-Category Assets (Section 10.4)
-- Never edit V1__baseline.sql. All IDs are UUID CHAR(36), UTC DATETIME(6), money DECIMAL(19,2).
-- No residential-only universal columns (bedrooms, monthly_rent) on assets!

CREATE TABLE categories (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    code VARCHAR(60) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description TEXT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    schema_version INT NOT NULL DEFAULT 1,
    allowed_units JSON NOT NULL,
    eligibility_note TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_categories_code UNIQUE (code),
    CONSTRAINT chk_categories_status CHECK (status IN ('ACTIVE', 'ARCHIVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_categories_status ON categories (status);

CREATE TABLE category_attributes (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    category_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    code VARCHAR(60) NOT NULL,
    name VARCHAR(100) NOT NULL,
    value_type VARCHAR(20) NOT NULL,
    required BOOLEAN NOT NULL DEFAULT FALSE,
    searchable BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    constraints_json JSON NOT NULL,
    position INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_cat_attr_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT,
    CONSTRAINT uk_cat_attr_code UNIQUE (category_id, code),
    CONSTRAINT chk_cat_attr_type CHECK (value_type IN ('STRING', 'INTEGER', 'DECIMAL', 'BOOLEAN', 'DATE', 'ENUM', 'MULTI_ENUM'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE assets (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    owner_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    category_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    category_version INT NOT NULL,
    title VARCHAR(160) NOT NULL,
    description TEXT NOT NULL,
    condition_code VARCHAR(20) NOT NULL,
    replacement_value DECIMAL(19, 2) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    current_pricing_rule_id CHAR(36) COLLATE utf8mb4_bin NULL,
    available_from DATETIME(6) NULL,
    available_until DATETIME(6) NULL,
    moderation_reason TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_assets_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT,
    CONSTRAINT chk_assets_status CHECK (status IN ('DRAFT', 'PENDING_REVIEW', 'PUBLISHED', 'REJECTED', 'PAUSED', 'ARCHIVED', 'SUSPENDED')),
    CONSTRAINT chk_assets_condition CHECK (condition_code IN ('NEW', 'GOOD', 'FAIR')),
    CONSTRAINT chk_assets_replacement CHECK (replacement_value >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_assets_status_cat_owner ON assets (status, category_id, owner_id);
CREATE FULLTEXT INDEX ft_assets_title_desc ON assets (title, description);

CREATE TABLE asset_attribute_values (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    asset_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    attribute_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    string_value VARCHAR(500) NULL,
    number_value DECIMAL(14, 3) NULL,
    boolean_value BOOLEAN NULL,
    date_value DATE NULL,
    json_value JSON NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_aav_asset FOREIGN KEY (asset_id) REFERENCES assets (id) ON DELETE CASCADE,
    CONSTRAINT fk_aav_attribute FOREIGN KEY (attribute_id) REFERENCES category_attributes (id) ON DELETE RESTRICT,
    CONSTRAINT uk_aav_asset_attr UNIQUE (asset_id, attribute_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_aav_attr_num ON asset_attribute_values (attribute_id, number_value);

CREATE TABLE asset_locations (
    asset_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    city VARCHAR(80) NOT NULL,
    locality VARCHAR(100) NOT NULL,
    state VARCHAR(80) NOT NULL,
    postal_code VARCHAR(12) NOT NULL,
    pickup_address VARCHAR(300) NOT NULL,
    public_lat DECIMAL(9, 6) NULL,
    public_lng DECIMAL(9, 6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (asset_id),
    CONSTRAINT fk_asset_loc_asset FOREIGN KEY (asset_id) REFERENCES assets (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_asset_loc_city_locality ON asset_locations (city, locality);

CREATE TABLE asset_images (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    asset_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    object_key VARCHAR(512) NOT NULL,
    mime_type VARCHAR(50) NOT NULL,
    bytes INT NOT NULL,
    position INT NOT NULL,
    alt_text VARCHAR(200) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_asset_images_asset FOREIGN KEY (asset_id) REFERENCES assets (id) ON DELETE CASCADE,
    CONSTRAINT uk_asset_images_key UNIQUE (object_key),
    CONSTRAINT uk_asset_images_pos UNIQUE (asset_id, position),
    CONSTRAINT chk_asset_images_mime CHECK (mime_type IN ('image/jpeg', 'image/png', 'image/webp'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
CREATE INDEX idx_core_audit_subject_created ON audit_logs (subject_id, created_at);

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
    CONSTRAINT chk_core_outbox_state CHECK (state IN ('PENDING', 'PUBLISHED', 'FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_core_outbox_state_next ON outbox_events (state, next_attempt_at);

-- Initial category catalogue (Section 1.2) — synthetic demo seed
INSERT INTO categories (id, code, name, description, status, schema_version, allowed_units, eligibility_note, created_at, updated_at, version) VALUES
    ('10000000-0000-0000-0000-000000000001', 'ELECTRONICS', 'Electronics', 'Cameras, laptops, projectors, and audio gear', 'ACTIVE', 1, '["HOUR","DAY","WEEK"]', 'Synthetic demo enabled', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0),
    ('10000000-0000-0000-0000-000000000002', 'TOOLS', 'Tools', 'Drills, pressure washers, and workshop tools', 'ACTIVE', 1, '["HOUR","DAY"]', 'Synthetic demo enabled', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0),
    ('10000000-0000-0000-0000-000000000003', 'VEHICLES', 'Vehicles', 'Bicycles, scooters, and synthetic demo vehicles', 'ACTIVE', 1, '["HOUR","DAY"]', 'Motor vehicles for synthetic demo only', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0),
    ('10000000-0000-0000-0000-000000000004', 'EVENT_EQUIPMENT', 'Event Equipment', 'Speakers, lighting, and stage gear', 'ACTIVE', 1, '["EVENT","DAY"]', 'Synthetic demo enabled', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0),
    ('10000000-0000-0000-0000-000000000005', 'FURNITURE', 'Furniture', 'Tables, chairs, and event furnishings', 'ACTIVE', 1, '["DAY","WEEK","MONTH"]', 'Synthetic demo enabled', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0),
    ('10000000-0000-0000-0000-000000000006', 'PROPERTIES', 'Properties', 'Halls, workspaces, and synthetic demo properties', 'ACTIVE', 1, '["HOUR","DAY","MONTH"]', 'Synthetic demo only', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0);

INSERT INTO category_attributes (id, category_id, code, name, value_type, required, searchable, active, constraints_json, position, created_at, updated_at, version) VALUES
    ('20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'brand', 'Brand', 'STRING', TRUE, TRUE, TRUE, '{"maxLength":80}', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0),
    ('20000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', 'model', 'Model', 'STRING', TRUE, FALSE, TRUE, '{"maxLength":80}', 1, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0),
    ('20000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000002', 'power_watts', 'Power (W)', 'INTEGER', FALSE, TRUE, TRUE, '{"min":1,"max":50000}', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0),
    ('20000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000003', 'brand', 'Brand', 'STRING', TRUE, TRUE, TRUE, '{"maxLength":80}', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0),
    ('20000000-0000-0000-0000-000000000005', '10000000-0000-0000-0000-000000000003', 'meter_unit', 'Meter Unit', 'ENUM', FALSE, TRUE, TRUE, '{"options":["NONE","KM"]}', 1, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0),
    ('20000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000006', 'capacity', 'Capacity', 'INTEGER', FALSE, TRUE, TRUE, '{"min":1,"max":10000}', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0);
