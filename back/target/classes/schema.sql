CREATE TABLE IF NOT EXISTS hospital_inventory (
    hospital_id VARCHAR(100) PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    available_beds INTEGER NOT NULL CHECK (available_beds >= 0)
);

CREATE TABLE IF NOT EXISTS hospital_specialty (
    hospital_id VARCHAR(100) NOT NULL REFERENCES hospital_inventory (hospital_id),
    specialty VARCHAR(64) NOT NULL,
    PRIMARY KEY (hospital_id, specialty)
);

CREATE INDEX IF NOT EXISTS idx_hospital_specialty_lookup
    ON hospital_specialty (specialty, hospital_id);
CREATE INDEX IF NOT EXISTS idx_hospital_available_beds
    ON hospital_inventory (hospital_id) WHERE available_beds > 0;

CREATE TABLE IF NOT EXISTS emergency_reservation (
    reservation_id UUID PRIMARY KEY,
    principal VARCHAR(300) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    request_fingerprint CHAR(64) NOT NULL,
    hospital_id VARCHAR(100) NOT NULL REFERENCES hospital_inventory (hospital_id),
    specialty VARCHAR(64) NOT NULL,
    reserved_at TIMESTAMPTZ NOT NULL,
    available_beds_after_reservation INTEGER NOT NULL CHECK (available_beds_after_reservation >= 0),
    UNIQUE (principal, idempotency_key)
);

CREATE TABLE IF NOT EXISTS reservation_outbox (
    event_id UUID PRIMARY KEY,
    event_type VARCHAR(100) NOT NULL,
    aggregate_id UUID NOT NULL REFERENCES emergency_reservation (reservation_id),
    payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_reservation_outbox_pending
    ON reservation_outbox (created_at, event_id) WHERE published_at IS NULL;
