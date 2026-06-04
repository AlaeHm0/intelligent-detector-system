-- ─────────────────────────────────────────────────────────────────────────
-- V1: Core schema for the Intelligent Detector System
--   rooms                -> registry of monitored rooms (one detector per room)
--   sensor_readings      -> raw sensor history (the "temperatures" table)
--   temperature_analyses -> AI report per reading (the final "report" table)
-- ─────────────────────────────────────────────────────────────────────────

CREATE TABLE rooms (
    id         BIGSERIAL PRIMARY KEY,
    code       VARCHAR(64)  NOT NULL UNIQUE,
    name       VARCHAR(128),
    floor      INTEGER,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE sensor_readings (
    id            BIGSERIAL PRIMARY KEY,
    room_id       BIGINT           NOT NULL REFERENCES rooms (id),
    temperature   DOUBLE PRECISION NOT NULL,
    humidity      DOUBLE PRECISION,
    motion        BOOLEAN          NOT NULL DEFAULT FALSE,
    device_health VARCHAR(16)      NOT NULL DEFAULT 'OK',
    recorded_at   TIMESTAMPTZ      NOT NULL,
    created_at    TIMESTAMPTZ      NOT NULL DEFAULT now()
);

CREATE INDEX idx_readings_room_recorded ON sensor_readings (room_id, recorded_at DESC);

CREATE TABLE temperature_analyses (
    id             BIGSERIAL PRIMARY KEY,
    room_id        BIGINT           NOT NULL REFERENCES rooms (id),
    reading_id     BIGINT           NOT NULL REFERENCES sensor_readings (id),
    current_temp   DOUBLE PRECISION NOT NULL,
    predicted_temp DOUBLE PRECISION NOT NULL,
    status         VARCHAR(16)      NOT NULL,
    cause          VARCHAR(512),
    diagnosis      VARCHAR(1024),
    confidence     DOUBLE PRECISION NOT NULL,
    report         TEXT,
    created_at     TIMESTAMPTZ      NOT NULL DEFAULT now()
);

CREATE INDEX idx_analyses_room_created ON temperature_analyses (room_id, created_at DESC);
CREATE INDEX idx_analyses_created      ON temperature_analyses (created_at DESC);
