-- Les identifiants historiques provenaient d'un en-tête fourni par le client.
ALTER TABLE incident
    ADD COLUMN author_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN city_id BIGINT,
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0,
    ALTER COLUMN title TYPE VARCHAR(150),
    ALTER COLUMN status SET DEFAULT 'REPORTED';

CREATE INDEX idx_incident_verified_author ON incident (author_id, created_at DESC)
    WHERE author_verified;
CREATE INDEX idx_incident_city ON incident (city_id, created_at DESC);
