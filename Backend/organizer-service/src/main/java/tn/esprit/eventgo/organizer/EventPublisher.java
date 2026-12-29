package tn.esprit.eventgo.organizer;

import java.util.concurrent.ExecutionException;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publie AVANT la fin de la transaction et attend la réponse de Kafka : si Kafka est arrêté,
 * le changement en base est annulé. Si c'est la base qui échoue juste après, l'opération est
 * rejouée avec le même eventId, et les consommateurs ignorent le doublon.
 */
@Component
@RequiredArgsConstructor
public class EventPublisher {

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    public void publish(String topic, DomainEvent event) {
        try {
            kafka.send(topic, event.correlationId(), json.writeValueAsString(event)).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PublishException(e);
        } catch (ExecutionException | RuntimeException e) {
            throw new PublishException(e);
        }
    }

    public static class PublishException extends RuntimeException {
        PublishException(Exception cause) {
            super("Kafka injoignable", cause);
        }
    }
}
