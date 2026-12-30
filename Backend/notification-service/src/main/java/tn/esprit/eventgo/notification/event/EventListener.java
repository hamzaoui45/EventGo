package tn.esprit.eventgo.notification.event;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tn.esprit.eventgo.notification.delivery.NotificationService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class EventListener {

    private final JsonMapper json;
    private final NotificationService notifications;
    private final DeadLetterPublisher deadLetters;

    @RabbitListener(queues = "#{rabbitConfig.queueNames()}")
    public void onEvent(String message, @Header(AmqpHeaders.RECEIVED_EXCHANGE) String topic) {
        try {
            notifications.accept(read(message));
        } catch (InvalidEventException e) {
            deadLetters.setAside(topic, message, e.getMessage());
        }
    }

    private DomainEvent read(String message) {
        DomainEvent event;
        try {
            event = json.readValue(message, DomainEvent.class);
        } catch (JacksonException e) {
            throw new InvalidEventException("JSON illisible : " + e.getOriginalMessage());
        }
        if (event == null || isBlank(event.eventId()) || isBlank(event.type())) {
            throw new InvalidEventException("eventId et type sont obligatoires");
        }
        return event;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
