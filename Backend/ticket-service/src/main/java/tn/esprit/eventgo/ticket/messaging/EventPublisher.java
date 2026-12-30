package tn.esprit.eventgo.ticket.messaging;

import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publie AVANT la fin de la transaction et attend la confirmation de RabbitMQ : si RabbitMQ est arrêté,
 * le changement en base est annulé. Si c'est la base qui échoue juste après, l'opération est
 * rejouée avec le même eventId, et les consommateurs ignorent le doublon.
 */
@Component
@RequiredArgsConstructor
public class EventPublisher {

    private static final long CONFIRM_TIMEOUT_SECONDS = 5;

    private final RabbitTemplate rabbit;
    private final JsonMapper json;

    public void publish(String exchange, DomainEvent event) {
        try {
            var correlation = new CorrelationData();
            rabbit.convertAndSend(exchange, event.type(), json.writeValueAsString(event), correlation);
            var confirm = correlation.getFuture().get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!confirm.ack()) {
                throw new IllegalStateException("Message refusé : " + confirm.reason());
            }
            if (correlation.getReturned() != null) {
                throw new IllegalStateException("Aucune file ne reçoit " + exchange);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PublishException(e);
        } catch (Exception e) {
            throw new PublishException(e);
        }
    }

    public static class PublishException extends RuntimeException {
        PublishException(Exception cause) {
            super("Événement non publié sur RabbitMQ", cause);
        }
    }
}
