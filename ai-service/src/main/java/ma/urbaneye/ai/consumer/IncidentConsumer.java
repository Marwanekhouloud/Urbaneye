package ma.urbaneye.ai.consumer;

import ma.urbaneye.ai.config.RabbitMQConfig;
import ma.urbaneye.ai.messaging.DeliveryHandler;
import ma.urbaneye.ai.service.IncidentAnalysisService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class IncidentConsumer {
    private final DeliveryHandler deliveries;
    private final IncidentAnalysisService service;

    public IncidentConsumer(DeliveryHandler deliveries, IncidentAnalysisService service) {
        this.deliveries = deliveries;
        this.service = service;
    }

    @RabbitListener(id = RabbitMQConfig.QUEUE, queues = RabbitMQConfig.QUEUE)
    public void receiveIncident(Message message) {
        deliveries.handle(message, incident -> {
            if (incident == null || incident.id() == null || incident.id() <= 0
                    || incident.description() == null || incident.description().isBlank()) {
                throw new IllegalArgumentException("Invalid incident.created");
            }
            String analysisId = "incident.created:" + incident.id();
            String messageId = message.getMessageProperties().getMessageId();
            if (messageId != null && messageId.startsWith("incident.created:") && !analysisId.equals(messageId)) {
                throw new IllegalArgumentException("Inconsistent incident id");
            }
            service.analyze(incident, analysisId);
        }, incident -> service.reportFailure(incident, "incident.created:" + incident.id()));
    }
}
