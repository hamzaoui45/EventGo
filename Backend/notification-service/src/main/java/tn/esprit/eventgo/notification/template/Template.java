package tn.esprit.eventgo.notification.template;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Modèle d'email, un par type d'événement. Modifiable en base sans redéployer. */
@Document("templates")
public record Template(@Id String eventType, String subject, String body) {
}
