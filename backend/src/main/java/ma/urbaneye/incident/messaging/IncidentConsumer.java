package ma.urbaneye.incident.messaging;

import ma.urbaneye.incident.event.IncidentEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class IncidentConsumer {
    @RabbitListener(queues = "incident.ai.queue")
    public void recieveIncident(IncidentEvent event){
        System.out.println("Message recue");
        System.out.println("ID"+event.getIncidentId());
        System.out.println("Description"+event.getDescription());
        System.out.println("category"+event.getCategory());

    }
}
