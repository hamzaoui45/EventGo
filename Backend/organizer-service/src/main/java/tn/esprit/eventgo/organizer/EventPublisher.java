package tn.esprit.eventgo.organizer;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class EventPublisher {
    private final RabbitTemplate rabbit;
    private final JsonMapper json;

    // Attendre la confirmation du broker avant de terminer la transaction locale.
    public void publish(String routingKey, DomainEvent event) {
        try {
            var receipt = new CorrelationData();
            rabbit.convertAndSend(RabbitConfig.EXCHANGE, routingKey, json.writeValueAsString(event), message -> {
                message.getMessageProperties().setMessageId(event.eventId());
                message.getMessageProperties().setCorrelationId(event.correlationId());
                return message;
            }, receipt);
            var confirm = receipt.getFuture().get(8, TimeUnit.SECONDS);
            if (!confirm.isAck() || receipt.getReturned() != null) {
                throw new IllegalStateException("Publication refusée ou sans destinataire");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PublishException(e);
        } catch (ExecutionException | TimeoutException | RuntimeException e) {
            throw new PublishException(e);
        }
    }

    public static class PublishException extends RuntimeException {
        PublishException(Exception cause) {
            super("Échec de publication RabbitMQ", cause);
        }
    }
}
