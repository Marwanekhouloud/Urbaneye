package ma.urbaneye.incident.messaging;

import ma.urbaneye.incident.config.RabbitMQConfig;
import ma.urbaneye.incident.event.IncidentEvent;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class IncidentProducer {
    private final RabbitTemplate rabbitTemplate;
    public IncidentProducer(RabbitTemplate rabbitTemplate){
        this.rabbitTemplate = rabbitTemplate;
    }
    public void sendIncident(IncidentEvent event){
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.ROUTING_KEY,
                event
        );
        System.out.println("incident envoyer a rabbit");
    }
}
