package ma.urbaneye.incident.incident;

import ma.urbaneye.incident.event.AnalysisResultEvent;
import ma.urbaneye.incident.municipalservice.MunicipalServiceRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncidentAnalysisService {
    private static final Logger log = LoggerFactory.getLogger(IncidentAnalysisService.class);
    private final IncidentRepository incidents;
    private final MunicipalServiceRepository services;
    private final JdbcTemplate jdbc;

    public IncidentAnalysisService(IncidentRepository incidents, MunicipalServiceRepository services, JdbcTemplate jdbc) {
        this.incidents = incidents;
        this.services = services;
        this.jdbc = jdbc;
    }

    public enum Outcome { APPLIED, DUPLICATE, STALE }

    @Transactional
    public Outcome apply(AnalysisResultEvent event) {
        validate(event);
        Incident incident = incidents.findById(event.incidentId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown incident"));
        if (!event.analysisId().equals("incident.created:" + incident.getId())) {
            return Outcome.STALE;
        }
        if (incident.getAnalysisStatus() != AnalysisStatus.PENDING) {
            return event.analysisId().equals(incident.getAnalysisId()) ? Outcome.DUPLICATE : Outcome.STALE;
        }

        int inserted = jdbc.update("""
                INSERT INTO analysis_inbox (analysis_id, event_id, incident_id)
                VALUES (?, ?, ?) ON CONFLICT DO NOTHING
                """, event.analysisId(), event.eventId(), event.incidentId());
        if (inserted == 0) {
            if (!Boolean.TRUE.equals(jdbc.queryForObject(
                    "SELECT EXISTS (SELECT 1 FROM analysis_inbox WHERE analysis_id = ? AND incident_id = ?)",
                    Boolean.class, event.analysisId(), event.incidentId()))) {
                throw new IllegalArgumentException("Reused transport id");
            }
            return Outcome.DUPLICATE;
        }

        // V2 does not enforce the uniqueness declared by the entity. Reject ambiguous recommendations.
        String recommendation = event.recommendedServiceName();
        if (recommendation != null && services.countByName(recommendation) != 1) {
            recommendation = null;
        }
        incident.applyAnalysis(event, recommendation);
        return Outcome.APPLIED;
    }

    private static void validate(AnalysisResultEvent e) {
        if (e == null || !Integer.valueOf(1).equals(e.eventVersion()) || e.eventId() == null
                || e.incidentId() == null || e.incidentId() <= 0 || e.analysisId() == null
                || !e.analysisId().matches("[a-zA-Z0-9:._-]{1,100}") || e.analyzedAt() == null
                || e.analyzerType() == null || !e.analyzerType().matches("[A-Z0-9_-]{1,40}")
                || e.summary() == null || e.summary().isBlank() || e.summary().length() > 500
                || e.analysisStatus() == null || e.analysisStatus() == AnalysisStatus.PENDING) {
            throw new IllegalArgumentException("Invalid analysis envelope");
        }
        if (e.severity() != null && (e.severity() < 1 || e.severity() > 5)
                || e.recommendedServiceName() != null && (e.recommendedServiceName().isBlank()
                || e.recommendedServiceName().length() > 100)
                || e.analysisStatus() == AnalysisStatus.DONE && (e.category() == null
                || e.category() == IncidentCategory.UNKNOWN || e.severity() == null)) {
            throw new IllegalArgumentException("Invalid classification");
        }
    }

    @Scheduled(fixedDelayString = "${urbaneye.analysis.monitor-ms:60000}")
    public void reportPending() {
        var overdue = jdbc.queryForList("""
                SELECT id FROM incident WHERE analysis_status = 'PENDING' AND author_verified
                AND created_at < now() - interval '10 minutes' ORDER BY created_at LIMIT 20
                """, Long.class);
        if (!overdue.isEmpty()) {
            log.warn("outcome=analysis-overdue oldestIncidentIds={}", overdue);
        }
    }
}
