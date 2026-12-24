package ma.urbaneye.incident.messaging;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class ConfirmedSender {
    private final RabbitTemplate rabbit;
    private final long timeoutMs;

    public ConfirmedSender(RabbitTemplate rabbit, @Value("${urbaneye.messaging.confirm-timeout-ms:5000}") long timeoutMs) {
        this.rabbit = rabbit;
        if (timeoutMs <= 0) {
            throw new IllegalArgumentException("Confirmation timeout must be positive");
        }
        this.timeoutMs = timeoutMs;
    }

    public void send(String exchange, String routingKey, Message message) {
        var confirmation = new CorrelationData();
        message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        rabbit.send(exchange, routingKey, message, confirmation);
        try {
            var result = confirmation.getFuture().get(timeoutMs, TimeUnit.MILLISECONDS);
            if (confirmation.getReturned() != null) {
                throw new ConfirmationFailure("UNROUTABLE", null);
            }
            if (!result.ack()) {
                throw new ConfirmationFailure("NACK", null);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ConfirmationFailure("INTERRUPTED", ex);
        } catch (TimeoutException ex) {
            throw new ConfirmationFailure("CONFIRM_TIMEOUT", ex);
        } catch (ExecutionException ex) {
            throw new ConfirmationFailure("CONFIRM_FAILED", ex);
        }
    }

    static final class ConfirmationFailure extends AmqpException {
        ConfirmationFailure(String reason, Throwable cause) {
            super(reason, cause);
        }
    }
}
