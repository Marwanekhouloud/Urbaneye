package ma.urbaneye.incident.config;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.support.converter.SimpleMessageConverter;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class RabbitMQConfig {
    public static final String EXCHANGE = "urbaneye.exchange";
    public static final String QUEUE = "incident.ai.queue";
    public static final String ROUTING_KEY = "incident.created";
    public static final String RESULT_QUEUE = "incident.analysis.result.queue";
    public static final String RESULT_KEY = "incident.analysis.result";
    public static final String DLX = "urbaneye.dlx";
    public static final String AI_DLQ = "incident.ai.dlq";
    public static final String RESULT_DLQ = "incident.analysis.result.dlq";

    @Bean
    public Declarables incidentTopology() {
        var exchange = new DirectExchange(EXCHANGE);
        var dlx = new DirectExchange(DLX);
        var created = new Queue(QUEUE, true);
        var results = new Queue(RESULT_QUEUE, true);
        var invalidCreated = new Queue(AI_DLQ, true);
        var invalidResults = new Queue(RESULT_DLQ, true);
        return new Declarables(exchange, dlx, created, results, invalidCreated, invalidResults,
                BindingBuilder.bind(created).to(exchange).with(ROUTING_KEY),
                BindingBuilder.bind(results).to(exchange).with(RESULT_KEY),
                BindingBuilder.bind(invalidCreated).to(dlx).with(AI_DLQ),
                BindingBuilder.bind(invalidResults).to(dlx).with(RESULT_DLQ));
    }

    // Keep conversion inside the listener so even invalid JSON reaches our confirmed DLQ path.
    @Bean
    public MessageConverter rawMessageConverter() {
        return new SimpleMessageConverter() {
            @Override
            public Object fromMessage(Message message) {
                return message.getBody();
            }
        };
    }
}
