package ma.urbaneye.ai.consumer;

import ma.urbaneye.ai.config.RabbitMQConfig;
import ma.urbaneye.ai.dto.IncidentEvent;
import ma.urbaneye.ai.dto.*;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;
@Component
public class IncidentConsumer {
    private final ObjectMapper objectMapper;
    public IncidentConsumer(ObjectMapper objectMapper){
        this.objectMapper = objectMapper;
    }
    @RabbitListener(queues = RabbitMQConfig.QUEUE)
    public void recieveIncident(Message message) throws JacksonException{
        String json = new String(message.getBody(), StandardCharsets.UTF_8);
        IncidentEvent incident =objectMapper.readValue(json, IncidentEvent.class);
        System.out.println("message recu");
        System.out.println("l'id de l'incident"+incident.id());
        System.out.println("description" + incident.description());
        System.out.println("categorie"+incident);
    }

}
