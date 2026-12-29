-- Phase 3: Search indexes and favourites table (never edit V1, V2, or V3)
CREATE INDEX idx_properties_search ON properties (status, city, type, bedrooms, monthly_rent);
CREATE INDEX idx_properties_status_rent ON properties (status, monthly_rent);
CREATE INDEX idx_properties_status_created ON properties (status, created_at);

CREATE TABLE favourites (
    user_id BIGINT NOT NULL,
    property_id BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id, property_id),
    CONSTRAINT fk_favourites_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_favourites_property FOREIGN KEY (property_id) REFERENCES properties (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
