package ma.urbaneye.ai.messaging;

import ma.urbaneye.ai.dto.IncidentEvent;
import ma.urbaneye.ai.service.IncidentAnalysisService.AnalyzerFailure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.ImmediateRequeueAmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.function.Consumer;

import static ma.urbaneye.ai.config.RabbitMQConfig.*;

@Component
public class DeliveryHandler {
    private static final Logger log = LoggerFactory.getLogger(DeliveryHandler.class);
    private final JsonMapper mapper = JsonMapper.builder()
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .enable(tools.jackson.databind.cfg.EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();
    private final RetryTemplate retries;
    private final ConfirmedSender sender;
    private final RabbitListenerEndpointRegistry registry;

    public DeliveryHandler(ConfirmedSender sender, RabbitListenerEndpointRegistry registry,
                           @Value("${urbaneye.messaging.max-retries:3}") int maxRetries,
                           @Value("${urbaneye.messaging.delay-ms:5000}") long delay,
                           @Value("${urbaneye.messaging.max-delay-ms:30000}") long maxDelay) {
        this.sender = sender;
        this.registry = registry;
        if (maxRetries < 0 || delay <= 0 || maxDelay < delay) {
            throw new IllegalArgumentException("Invalid retry limits");
        }
        retries = new RetryTemplate(RetryPolicy.builder().maxRetries(maxRetries)
                .delay(Duration.ofMillis(delay)).multiplier(3).maxDelay(Duration.ofMillis(maxDelay))
                .predicate(error -> !Thread.currentThread().isInterrupted()
                        && error instanceof RuntimeException && !(error instanceof IllegalArgumentException))
                .build());
    }

    public void handle(Message message, Consumer<IncidentEvent> process, Consumer<IncidentEvent> onFailure) {
        IncidentEvent event;
        try {
            event = mapper.readValue(message.getBody(), IncidentEvent.class);
        } catch (JacksonException ex) {
            deadLetter(message, "INVALID_JSON", 1);
            return;
        }
        int[] attempts = {0};
        try {
            retries.execute(() -> {
                attempts[0]++;
                try {
                    process.accept(event);
                    return null;
                } catch (RuntimeException ex) {
                    String reason = reason(ex);
                    log.warn("routingKey={} incidentId={} attempt={} outcome=error reason={}",
                            message.getMessageProperties().getReceivedRoutingKey(),
                            event == null ? null : event.id(), attempts[0], reason);
                    throw ex;
                }
            });
        } catch (RetryException ex) {
            if (Thread.currentThread().isInterrupted()) {
                throw new ImmediateRequeueAmqpException("Listener interrupted");
            }
            var failure = ex.getLastException();
            if (failure instanceof Error error) {
                throw error;
            }
            if (failure instanceof AnalyzerFailure) {
                try {
                    onFailure.accept(event);
                } catch (RuntimeException unavailable) {
                    deadLetter(message, "FAILED_RESULT_UNCONFIRMED", attempts[0]);
                    return;
                }
            }
            deadLetter(message, reason(failure), attempts[0]);
        }
    }

    private static String reason(Throwable failure) {
        return failure instanceof ConfirmedSender.ConfirmationFailure
                ? failure.getMessage() : failure.getClass().getSimpleName();
    }

    private void deadLetter(Message message, String reason, int attempts) {
        var original = message.getMessageProperties();
        var copy = new MessageProperties();
        copy.setContentType(original.getContentType());
        copy.setContentEncoding(original.getContentEncoding());
        copy.setMessageId(original.getMessageId());
        copy.setCorrelationId(original.getCorrelationId());
        copy.setHeader("x-original-key", original.getReceivedRoutingKey());
        copy.setHeader("x-failure", reason);
        copy.setHeader("x-attempts", attempts);
        try {
            sender.send(DLX, AI_DLQ, new Message(message.getBody(), copy));
            log.warn("outcome=dead-lettered routingKey={} attempts={} reason={}", AI_DLQ, attempts, reason);
        } catch (RuntimeException ex) {
            // Never ACK the only remaining copy or hot-loop on an unavailable DLQ.
            log.error("outcome=listener-paused queue={} reason=DLQ_UNCONFIRMED", QUEUE);
            registry.getListenerContainer(QUEUE).stop(() -> log.warn("Listener stopped. Repair routing and restart."));
            throw new ImmediateRequeueAmqpException("DLQ unavailable");
        }
    }
}
