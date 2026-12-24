package ma.urbaneye.incident.messaging;

import ma.urbaneye.incident.config.RabbitMQConfig;
import ma.urbaneye.incident.incident.IncidentAnalysisService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class IncidentAnalysisConsumer {
    private static final Logger log = LoggerFactory.getLogger(IncidentAnalysisConsumer.class);
    private final DeliveryHandler deliveries;
    private final IncidentAnalysisService service;

    public IncidentAnalysisConsumer(DeliveryHandler deliveries, IncidentAnalysisService service) {
        this.deliveries = deliveries;
        this.service = service;
    }

    @RabbitListener(id = RabbitMQConfig.RESULT_QUEUE, queues = RabbitMQConfig.RESULT_QUEUE)
    public void receive(Message message) {
        deliveries.handle(message, event -> {
            var outcome = service.apply(event);
            log.info("outcome={} routingKey={} incidentId={} eventId={} analysisId={} correlationId={}",
                    outcome, RabbitMQConfig.RESULT_KEY, event.incidentId(), event.eventId(),
                    event.analysisId(), event.analysisId());
        });
    }
}
