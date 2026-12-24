ALTER TABLE incident
    ADD COLUMN analysis_id VARCHAR(100),
    ADD COLUMN analysis_summary VARCHAR(500),
    ADD COLUMN recommended_service_name VARCHAR(100),
    ADD COLUMN analyzed_at TIMESTAMPTZ,
    ADD COLUMN analyzer_type VARCHAR(40),
    ADD CONSTRAINT chk_incident_analysis_result CHECK (
        analysis_id IS NULL OR (
            analysis_status IN ('DONE', 'NEEDS_REVIEW', 'FAILED')
            AND analyzed_at IS NOT NULL AND analyzer_type IS NOT NULL AND analysis_summary IS NOT NULL
            AND (severity IS NULL OR severity BETWEEN 1 AND 5)
            AND (analysis_status <> 'DONE' OR (category IS NOT NULL AND category <> 'UNKNOWN' AND severity IS NOT NULL))
        )
    );

CREATE INDEX idx_incident_analysis_pending ON incident (created_at)
    WHERE analysis_status = 'PENDING' AND author_verified;

CREATE TABLE analysis_inbox (
    analysis_id VARCHAR(100) PRIMARY KEY,
    event_id UUID NOT NULL UNIQUE,
    incident_id BIGINT NOT NULL REFERENCES incident(id),
    received_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_analysis_inbox_incident ON analysis_inbox (incident_id);
