package ma.urbaneye.ai.config;

import org.springframework.amqp.core.*;
//import org.springframework.amqp.core.BindingBuilder;
//import org.springframework.amqp.core.DirectExchange;
//import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    //exchange/queue/routingkey

    public static final String EXCHANGE = "urbaneye.exchange";
    public static final String QUEUE = "incident.ai.queue";
    public static final String ROUTING_KEY = "incident.created";
    @Bean
    public DirectExchange exchange(){
        return new DirectExchange(EXCHANGE);
    }

    @Bean
    public Queue queue(){
        return new Queue(QUEUE, true);
    }

    @Bean
    public Binding binding(){
        return BindingBuilder.bind(queue()).to(exchange()).with(ROUTING_KEY);
    }
}
