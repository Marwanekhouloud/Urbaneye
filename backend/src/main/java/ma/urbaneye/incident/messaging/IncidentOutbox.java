package ma.urbaneye.incident.messaging;

import ma.urbaneye.incident.event.IncidentEvent;
import ma.urbaneye.incident.incident.Incident;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class IncidentOutbox {
    private static final Logger log = LoggerFactory.getLogger(IncidentOutbox.class);
    private final JdbcTemplate jdbc;
    private final IncidentProducer producer;
    private final TransactionTemplate transactions;

    public IncidentOutbox(JdbcTemplate jdbc, IncidentProducer producer, TransactionTemplate transactions) {
        this.jdbc = jdbc;
        this.producer = producer;
        this.transactions = transactions;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(Incident incident) {
        jdbc.update("INSERT INTO incident_outbox (incident_id, description, category) VALUES (?, ?, ?)",
                incident.getId(), incident.getDescription(), incident.getCategory());
    }

    @Scheduled(fixedDelayString = "${urbaneye.outbox.interval-ms:1000}")
    public void publishPending() {
        // Une transaction par message, avec un nombre borné d'envois par passage.
        for (int i = 0; i < 25; i++) {
            if (!Boolean.TRUE.equals(transactions.execute(status -> publishNext()))) {
                return;
            }
        }
    }

    private boolean publishNext() {
        var pending = jdbc.query("""
                SELECT incident_id, description, category FROM incident_outbox
                WHERE available_at <= now()
                ORDER BY available_at, incident_id LIMIT 1 FOR UPDATE SKIP LOCKED
                """, (row, index) -> new IncidentEvent(row.getLong("incident_id"),
                row.getString("description"), row.getString("category")));
        if (pending.isEmpty()) {
            return false;
        }
        IncidentEvent event = pending.getFirst();
        try {
            producer.sendIncident(event);
        } catch (AmqpException ex) {
            jdbc.update("""
                    UPDATE incident_outbox SET available_at = now() + interval '10 seconds'
                    WHERE incident_id = ?
                    """, event.getIncidentId());
            log.warn("Envoi différé pour l'incident {} ({})", event.getIncidentId(), ex.getClass().getSimpleName());
            return false;
        }
        jdbc.update("DELETE FROM incident_outbox WHERE incident_id = ?", event.getIncidentId());
        return true;
    }
}
