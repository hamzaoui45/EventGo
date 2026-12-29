package tn.esprit.eventgo.notification.event;

import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;
import org.apache.kafka.clients.admin.NewTopic;
import tn.esprit.eventgo.notification.NotificationProperties;

@Configuration
public class KafkaConfig {

    static final String DEAD_LETTER_SUFFIX = "-dlt";

    @Bean
    KafkaAdmin.NewTopics topics(NotificationProperties props) {
        return new KafkaAdmin.NewTopics(props.topics().stream()
                .flatMap(t -> java.util.stream.Stream.of(t, t + DEAD_LETTER_SUFFIX))
                .map(t -> TopicBuilder.name(t).partitions(1).replicas(1).build())
                .toArray(NewTopic[]::new));
    }

    /**
     * Événement invalide : mis de côté tout de suite dans "topic-dlt".
     * Panne (MongoDB arrêté) : on réessaie sans limite, aucun événement n'est perdu.
     */
    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<Object, Object> kafka) {
        var recoverer = new DeadLetterPublishingRecoverer(kafka,
                (record, e) -> new TopicPartition(record.topic() + DEAD_LETTER_SUFFIX, 0));
        var handler = new DefaultErrorHandler(recoverer, new FixedBackOff(5_000, FixedBackOff.UNLIMITED_ATTEMPTS));
        handler.addNotRetryableExceptions(InvalidEventException.class);
        return handler;
    }
}
