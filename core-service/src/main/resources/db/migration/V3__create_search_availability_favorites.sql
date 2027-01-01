-- Rento v2 Core Service (rento_core) — Availability blocks & Saved assets (Section 10.4)
-- Never edit V1__baseline.sql or V2__create_catalogue_schema.sql.

CREATE TABLE availability_blocks (
    id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    asset_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    start_at DATETIME(6) NOT NULL,
    end_at DATETIME(6) NOT NULL,
    reason VARCHAR(200) NOT NULL,
    kind VARCHAR(20) NOT NULL DEFAULT 'OWNER_BLOCK',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_avail_blocks_asset FOREIGN KEY (asset_id) REFERENCES assets (id) ON DELETE CASCADE,
    CONSTRAINT chk_avail_blocks_dates CHECK (end_at > start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_avail_blocks_asset_dates ON availability_blocks (asset_id, start_at, end_at);

CREATE TABLE saved_assets (
    user_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    asset_id CHAR(36) COLLATE utf8mb4_bin NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (user_id, asset_id),
    CONSTRAINT fk_saved_assets_asset FOREIGN KEY (asset_id) REFERENCES assets (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
