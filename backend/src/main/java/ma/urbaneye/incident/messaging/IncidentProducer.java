package ma.urbaneye.incident.messaging;

import ma.urbaneye.incident.config.RabbitMQConfig;
import ma.urbaneye.incident.event.IncidentEvent;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class IncidentProducer {
    private final ConfirmedSender sender;
    private final ObjectMapper mapper;

    public IncidentProducer(ConfirmedSender sender, ObjectMapper mapper) {
        this.sender = sender;
        this.mapper = mapper;
    }

    public void sendIncident(IncidentEvent event) {
        var properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setMessageId("incident.created:" + event.getIncidentId());
        properties.setCorrelationId(properties.getMessageId());
        sender.send(RabbitMQConfig.EXCHANGE, RabbitMQConfig.ROUTING_KEY,
                new Message(mapper.writeValueAsBytes(event), properties));
    }
}
