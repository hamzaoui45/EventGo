package tn.esprit.eventgo.notification.delivery;

import java.time.Instant;
import lombok.Builder;
import lombok.Getter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Getter
@Builder
@Document("notifications")
@CompoundIndex(name = "to_send", def = "{'status': 1, 'dueAt': 1}")
public class Notification {

    @Id
    private String id;

    /** Unique : le même événement reçu deux fois ne crée qu'une notification. */
    @Indexed(unique = true)
    private String eventId;

    private String type;
    private String correlationId;
    private String customerId;
    private String email;
    private String subject;
    private String body;

    private DeliveryStatus status;
    private int attempts;
    /** PENDING : heure du prochain essai. SENDING : heure où un autre worker peut reprendre. */
    private Instant dueAt;
    private String lastError;
    private Instant createdAt;
    private Instant sentAt;
}
