package ma.urbaneye.incident.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;

@Configuration
public class RabbitMQConfig {
    public static final String EXCHANGE = "urbaneye.exchange";
    public static final String QUEUE = "incident.ai.queue";
    public static final String ROUTING_KEY = "incident.created";

    @Bean
    public DirectExchange incidentExchange() {
        return new DirectExchange(EXCHANGE);
    }

    @Bean
    public Queue incidentQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    public Binding incidentBinding(){
        return BindingBuilder.bind(incidentQueue()).to(incidentExchange()).with(ROUTING_KEY);
    }

    @Bean
    public MessageConverter messageConverter(){
        return new JacksonJsonMessageConverter();
    }
}
