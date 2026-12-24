package ma.urbaneye.ai.publisher;

import ma.urbaneye.ai.event.AnalysisResultEvent;
import ma.urbaneye.ai.messaging.ConfirmedSender;
import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import static ma.urbaneye.ai.config.RabbitMQConfig.*;

@Component
public class AnalysisResultPublisher {
    private static final Logger log = LoggerFactory.getLogger(AnalysisResultPublisher.class);
    private final ConfirmedSender sender;
    private final ObjectMapper mapper;

    public AnalysisResultPublisher(ConfirmedSender sender, ObjectMapper mapper) {
        this.sender = sender;
        this.mapper = mapper;
    }

    public void publish(AnalysisResultEvent event) {
        var properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setMessageId(event.eventId().toString());
        properties.setCorrelationId(event.analysisId());
        sender.send(EXCHANGE, RESULT_KEY, new Message(mapper.writeValueAsBytes(event), properties));
        log.info("outcome=confirmed incidentId={} analysisId={} eventId={} correlationId={} routingKey={} status={}",
                event.incidentId(), event.analysisId(), event.eventId(), properties.getCorrelationId(),
                RESULT_KEY, event.analysisStatus());
    }
}
