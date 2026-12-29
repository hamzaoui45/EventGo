package tn.esprit.eventgo.notification.delivery;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tn.esprit.eventgo.notification.event.DomainEvent;
import tn.esprit.eventgo.notification.event.InvalidEventException;
import tn.esprit.eventgo.notification.template.TemplateRenderer;
import tn.esprit.eventgo.notification.template.TemplateRepository;

/** Transforme un événement en notification à envoyer. L'envoi lui-même est fait par DeliveryWorker. */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notifications;
    private final TemplateRepository templates;
    private final TemplateRenderer renderer;

    public void accept(DomainEvent event) {
        var template = templates.findById(event.type());
        if (template.isEmpty()) {
            log.debug("Type {} sans modèle d'email, ignoré", event.type());
            return;
        }
        var to = event.recipient();
        if (to == null || to.email() == null || !to.email().contains("@")) {
            throw new InvalidEventException("Email du destinataire manquant ou invalide");
        }
        var mail = renderer.render(template.get(), event);
        Instant now = Instant.now();
        try {
            notifications.insert(Notification.builder()
                    .eventId(event.eventId())
                    .type(event.type())
                    .correlationId(event.correlationId())
                    .customerId(to.customerId())
                    .email(to.email())
                    .subject(mail.subject())
                    .body(mail.body())
                    .status(DeliveryStatus.PENDING)
                    .dueAt(now)
                    .createdAt(now)
                    .build());
            log.info("{} à notifier [correlationId={}]", event.type(), event.correlationId());
        } catch (DuplicateKeyException e) {
            log.info("Événement {} déjà reçu, ignoré", event.eventId());
        }
    }
}
