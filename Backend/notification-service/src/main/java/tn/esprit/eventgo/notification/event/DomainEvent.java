package tn.esprit.eventgo.notification.event;

import java.time.Instant;
import java.util.Map;

/** Format commun de tous les événements RabbitMQ d'EventGo. */
public record DomainEvent(
        String eventId,
        String type,
        Instant occurredAt,
        String correlationId,
        Recipient recipient,
        Map<String, Object> data) {

    public record Recipient(String customerId, String name, String email) {
    }
}
