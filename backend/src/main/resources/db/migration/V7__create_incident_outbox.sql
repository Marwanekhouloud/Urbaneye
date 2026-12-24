CREATE TABLE incident_outbox (
    incident_id BIGINT PRIMARY KEY REFERENCES incident(id),
    description TEXT NOT NULL,
    category VARCHAR(50),
    available_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_incident_outbox_ready ON incident_outbox (available_at, incident_id);
