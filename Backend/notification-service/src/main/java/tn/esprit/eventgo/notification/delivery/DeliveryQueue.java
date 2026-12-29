package tn.esprit.eventgo.notification.delivery;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import tn.esprit.eventgo.notification.NotificationProperties;

/** Changements d'état atomiques : deux instances du service ne prennent jamais le même envoi. */
@Component
@RequiredArgsConstructor
public class DeliveryQueue {

    private final MongoTemplate mongo;
    private final NotificationProperties props;

    Optional<Notification> claimNext() {
        Instant now = Instant.now();
        var due = query(where("status").in(DeliveryStatus.PENDING, DeliveryStatus.SENDING).and("dueAt").lte(now))
                .with(Sort.by("dueAt"));
        var claim = new Update()
                .set("status", DeliveryStatus.SENDING)
                .set("dueAt", now.plus(props.lease()))
                .inc("attempts", 1);
        return Optional.ofNullable(mongo.findAndModify(
                due, claim, FindAndModifyOptions.options().returnNew(true), Notification.class));
    }

    void markSent(Notification n) {
        mongo.updateFirst(claimed(n), new Update()
                .set("status", DeliveryStatus.SENT)
                .set("sentAt", Instant.now())
                .unset("dueAt")
                .unset("lastError"), Notification.class);
    }

    void markFailed(Notification n, String error) {
        var update = new Update().set("lastError", error);
        if (n.getAttempts() >= props.maxAttempts()) {
            update.set("status", DeliveryStatus.FAILED).unset("dueAt");
        } else {
            Duration delay = props.firstRetryDelay().multipliedBy(1L << (n.getAttempts() - 1));
            update.set("status", DeliveryStatus.PENDING).set("dueAt", Instant.now().plus(delay));
        }
        mongo.updateFirst(claimed(n), update, Notification.class);
    }

    /** Relance manuelle. Faux si la notification n'est pas FAILED. */
    public boolean requeue(String id) {
        var failed = query(where("_id").is(id).and("status").is(DeliveryStatus.FAILED));
        return mongo.updateFirst(failed, new Update()
                .set("status", DeliveryStatus.PENDING)
                .set("attempts", 0)
                .set("dueAt", Instant.now()), Notification.class).getModifiedCount() == 1;
    }

    /** Ne modifie rien si un autre worker a repris l'envoi entre-temps. */
    private static Query claimed(Notification n) {
        return query(where("_id").is(n.getId())
                .and("status").is(DeliveryStatus.SENDING)
                .and("attempts").is(n.getAttempts()));
    }
}
