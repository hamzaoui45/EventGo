package tn.esprit.eventgo.notification.event;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.stereotype.Component;
import tn.esprit.eventgo.notification.delivery.NotificationService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class EventListener {

    private final JsonMapper json;
    private final NotificationService notifications;

    @RabbitListener(errorHandler = "retryAfterFailure", queues = {"notification.payment", "notification.reservation", "notification.customer", "notification.organizer"})
    public void onEvent(String message) {
        try {
            notifications.accept(read(message));
        } catch (InvalidEventException e) {
            throw new AmqpRejectAndDontRequeueException("Notification invalide", e);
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
